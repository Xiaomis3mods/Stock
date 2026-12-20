# Plan Técnico: Mercadito Desktop (Windows `.exe`)

Este plan define cómo crear una versión de escritorio **100% local para Windows (`.exe`)** en un proyecto/repositorio separado, manteniendo compatibilidad total de datos y sincronización WiFi local con **Mercadito Android v3.0**.

---

## 1. Arquitectura recomendada

**Opción recomendada (menor fricción y misma UI/lógica): Kotlin + Compose Multiplatform (Desktop JVM)**
- Reutiliza directamente gran parte del código Kotlin actual (modelos, validaciones, `BackupManager`, lógica de cierre de caja, hash SHA-256 de contraseñas, `LicensePlan` y protocolo TCP/UDP).
- Base de datos local: **SQLite** (via SQLDelight, Exposed o JDBC `sqlite-jdbc`).
- Empaquetado nativo Windows: **Compose Desktop `packageExe` / `packageMsi`** (genera instalador `.exe` con JRE integrado, sin exigir Java instalado en la PC).
- Compilación automática del `.exe`: flujo de **GitHub Actions** en `runs-on: windows-latest` (igual que el APK actual en `ubuntu-latest`).

**Alternativa ligera:** **Tauri (React/TypeScript + Rust)** o **Electron** con `better-sqlite3`, implementando el mismo protocolo JSON descrito abajo.

---

## 2. Esquema de datos compatible (SQLite · 7 tablas)

Debe replicar las mismas tablas y columnas de `MercaditoDatabase` (versión 4) para permitir exportar/importar respaldos JSON (`schemaVersion: 3`) y sincronizar con Android sin pérdida de datos:

1. `categories` (`id`, `name` único sin distinguir mayúsculas).
2. `units` (`id`, `name` único — `kg`, `lb`, `L`, `Oz`, `pza`, `caja`, `lata`, `botella`, `bolsa`, `paq`, `manojo`, `docena`).
3. `products` (`id`, `name`, `category`, `unit`, `costPrice`, `salePrice`, `stock`, `minStock`, `notes`, `createdAt`, `updatedAt`).
4. `movements` (`id`, `productId`, `productName`, `category`, `unit`, `type`, `quantity`, `unitCost`, `unitPrice`, `totalAmount`, `profit`, `reason`, `dateKey`, `timestamp`, `performedBy`).
   - Tipos (`MovementType`): `SALE`, `RESTOCK`, `ADJUSTMENT_OUT`, `SHRINKAGE`, `ADJUSTMENT_IN`.
5. `users` (`id`, `username` único, `displayName`, `role` [`ADMIN`/`CASHIER`], `passwordHash`, `isActive`, `createdAt`).
6. `cash_closures` (`id`, `dateKey`, `startedAt`, `closedAt`, `closedByUserId`, `closedByName`, `openingCash`, `totalSales`, `totalCost`, `totalShrinkage`, `netProfit`, `saleTicketsCount`, `saleItemsCount`, `unitsSold`, `expectedCash`, `countedCash`, `difference`, `breakdownJson`, `note`).
7. `cash_register_sessions` (`id`, `dateKey`, `openedAt`, `openedByUserId`, `openedByName`, `openedByRole`, `openingCash`, `openingNote`, `isOpen`, `closedAt`, `closedByUserId`, `closedByName`, `closedByRole`, `closureId`, `totalSales`, `expectedCash`, `countedCash`, `difference`, `closingNote`).

---

## 3. Protocolo de sincronización WiFi local (Android ↔ PC)

La app de PC será 100% interoperable con los teléfonos Android v3.0 usando mensajes JSON delimitados por salto de línea (`\n`, UTF-8):

- **Puerto TCP servidor:** `47831` (con fallback a puerto libre si está ocupado).
- **Puerto UDP discovery beacon:** `47832`.
- **Servicio mDNS/NSD:** `_mercadito._tcp.` (opcional en PC; el barrido TCP `/24` funciona directo en Windows y hotspots).
- **Mensajes soportados:**
  - `BEACON` / `DISCOVER`: `{ type, deviceId, businessName, deviceLabel, port }`
  - `PAIR_REQUEST` → respuesta inmediata `ACK`; el equipo remoto muestra diálogo de aprobación manual.
  - `PAIR_ACCEPT` (con `pairToken` de 32 chars hex) / `PAIR_REJECT`.
  - `PING` / `PONG` (verifica estado en línea con `pairToken`).
  - `SNAPSHOT` (`pairToken`, `businessUpdatedAt`, `wantReply`, `payloadJson` en formato `mercadito_local_backup` v3).
  - `UNPAIR` (`pairToken`).
- **Fusión sin conflictos:**
  - Unión de `categories`, `units`, `users` (por nombre/usuario en minúsculas).
  - Unión de `movements` por clave natural `(timestamp, productName, type, quantity, performedBy)`, aplicando deltas de stock únicamente a movimientos nuevos.
  - Unión de `cashClosures` y `cashRegisterSessions` (priorizando estado cerrado si cualquiera cerró).
  - Perfil de negocio (`businessName`, `businessType`, `ownerName`, `phone`, `address`, `currencySymbol`) actualizado por `businessUpdatedAt` (sin sobrescribir tema ni licencia local).
- **Firewall de Windows:** el instalador `.exe` debe solicitar permiso de red **Privada** en el primer inicio (puertos TCP `47831` y UDP `47832`).

---

## 4. Licencia local y seguridad

- Misma lista de planes: `1h`, `5h`, `12h`, `24h` (1 día), `15d`, `1m`, `3m`, `6m`, `1y` y `Licencia Pro` (sin caducidad).
- Bloqueo completo al vencer (con reloj monótono `licenseLastSeenAt` contra retroceso de fecha).
- Reactivación únicamente con la misma clave maestra verificada por SHA-256 (sin borrar ningún dato local).
- Contraseñas de perfiles (`ADMIN`/`CASHIER`) compatibles con el hash existente en `PasswordHasher`.

---

## 5. Estructura sugerida del nuevo repositorio Windows

```text
mercadito-desktop/
├── build.gradle.kts                 # Compose Multiplatform Desktop + packageExe
├── src/main/kotlin/com/mercadito/
│   ├── Main.kt                      # Ventana principal (atajos teclado POS)
│   ├── data/                        # SQLite, Repositorios, BackupManager, LicensePlan
│   ├── sync/                        # SyncModels, SyncPreferences, LocalWifiSyncManager
│   ├── pdf/                         # Generador de reportes PDF (PDFBox/OpenPDF)
│   └── ui/                          # Pantallas: Setup, Licencia, Login, POS, Inicio, Inventario, Reportes, Ajustes
└── .github/workflows/build-exe.yml  # Compila instalador .exe en windows-latest
```

---

## 6. Mejoras recomendadas para PC (Fase 2)

- Atajos de teclado en Caja (`F2` buscar, `F4` cobrar, `Esc` cancelar, `+`/`-` cantidad).
- Soporte para lector de código de barras USB (funciona como teclado).
- Impresión directa de tickets térmicos (58mm/80mm) y reportes PDF en escritorio.
- Respaldo automático diario en carpeta `Documentos/MercaditoBackups`.
- Inicio minimizado en bandeja del sistema (*system tray*) para mantener la sincronización WiFi activa.

---

## 7. Pasos para ponerlo en marcha

1. Crear un nuevo repositorio en GitHub (ej. `mercadito-desktop`).
2. Inicializar proyecto Kotlin Compose Desktop con `build.gradle.kts` (`nativeDistributions { targetFormats(TargetFormat.Exe) }`, `includeAllModules = true` o módulos SQL/net/crypto).
3. Migrar `data/`, `sync/` y `ui/` adaptando `SharedPreferences` → `java.util.prefs.Preferences` o archivo JSON en `%APPDATA%\Mercadito`, y `Room` → `sqlite-jdbc`.
4. Añadir `.github/workflows/build-exe.yml` con `runs-on: windows-latest` ejecutando `./gradlew packageExe` y subiendo el `.exe` como artefacto (igual que `build-apk.yml`).
5. Probar vinculación manual y sincronización en tiempo real entre **PC Windows ↔ Android v3.0** en la misma red WiFi o hotspot.
