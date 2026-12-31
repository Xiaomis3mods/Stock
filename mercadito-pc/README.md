# Mercadito PC (Windows `.exe`)

Proyecto de escritorio independiente basado en **Electron + `sql.js` (SQLite WASM puro)** que reutiliza exactamente la interfaz web de **Mercadito v10.0** (`web/`).

## Compilar `.exe` en GitHub Actions

1. Crea un **repositorio nuevo** en GitHub (por ejemplo `mercadito-pc`).
2. Sube **todo el contenido** de esta carpeta `mercadito-pc/` a la raíz de ese nuevo repositorio (incluyendo `.github/workflows/build-exe.yml` y la carpeta `web/`).
3. *(Opcional)* Para habilitar **Renovar licencia** y el panel **Desarrollador** (Modo Tienda / Modo Restaurante), agrega el secreto en GitHub:
   - **Settings → Secrets and variables → Actions → New repository secret**
   - Nombre: `MERCADITO_ADMIN_PASSWORD_SHA256`
   - Valor: hash SHA-256 en minúsculas de tu contraseña maestra.
     Puedes generarlo con:
     ```bash
     node -e "console.log(require('crypto').createHash('sha256').update('TU_CLAVE').digest('hex'))"
     ```
4. Ve a la pestaña **Actions**, espera a que termine **Build Mercadito PC (.exe)** y descarga **Mercadito-Windows-EXE** (instalador NSIS + versión portable `.exe`).

## Ejecutar en modo local (desarrollo)

```bash
npm install
npm start
```

- **Usuario inicial:** `admin`
- **Contraseña inicial:** `admin123` (o la definida en la variable de entorno `MERCADITO_INITIAL_ADMIN_PASS`). Cámbiala desde Ajustes tras el primer inicio.
- **Datos guardados en:** `%APPDATA%\mercadito-pc\` (`mercadito_local.db`, `settings.json`, `pos_accounts.json`, `product_photos/`).
- **Acceso LAN opcional:** mientras la app está abierta, otros dispositivos en la misma red WiFi pueden abrir `http://IP_DE_TU_PC:8080`.
