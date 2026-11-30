<h1 align="left">
  <img src="Cotiza3D.png" alt="Cotiza3D Logo" width="40" height="40" align="center" style="vertical-align: middle; margin-right: 10px;" />
  Cotiza3D
</h1>

[![Platform](https://img.shields.io/badge/Platform-Web%20%7C%20Android-0ea5e9.svg)](https://cotiza3d.sgnia.xyz/)
[![Language](https://img.shields.io/badge/Kotlin-2.0.21-7f52ff.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Frontend](https://img.shields.io/badge/TailwindCSS-3.4-38bdf8.svg?logo=tailwindcss&logoColor=white)](https://tailwindcss.com/)
[![3D Engine](https://img.shields.io/badge/Three.js-r128-black.svg?logo=three.js&logoColor=white)](https://threejs.org/)
[![Database](https://img.shields.io/badge/Database-Turso%20%2F%20libSQL-4ff8d2.svg?logo=sqlite&logoColor=black)](https://turso.tech/)
[![License](https://img.shields.io/badge/License-MIT-emerald.svg)](LICENSE)

Sistema empresarial de cotización, costeo y emisión de comprobantes digitales para talleres y servicios profesionales de manufactura aditiva (impresión 3D FDM y SLA). Desarrollado por SGNIA. Disponible en versión Web y aplicación nativa para Android, con sincronización bidireccional en la nube mediante Turso (libSQL).

---

## Enlaces del Proyecto

- **Despliegue Web Oficial:** [https://cotiza3d.sgnia.xyz/](https://cotiza3d.sgnia.xyz/)
- **Instalador Android (APK):** [Descargar Cotiza3D.apk](Cotiza3D.apk)
- **Repositorio de Código:** [https://github.com/Gamavg06/Cotiza3D](https://github.com/Gamavg06/Cotiza3D)

---

## Arquitectura del Sistema

```mermaid
flowchart TD
    subgraph Clientes["Plataformas de Usuario"]
        Web["Web PC / Navegador (HTML5 + Tailwind + Three.js)"]
        App["App Android Nativa (Kotlin + Jetpack Compose)"]
    end

    subgraph AlmacenamientoLocal["Capa Local Offline-First"]
        LocalWeb["LocalStorage + Cache de Mallas 3D"]
        LocalAndroid["SQLite Room / SharedPreferences"]
    end

    subgraph Nube["Infraestructura Cloud"]
        Turso["Turso Cloud Database (libSQL Distribución Global)"]
    end

    subgraph Salidas["Documentación y Notificaciones"]
        PDF["Comprobante PDF Ejecutivo (@media print / PdfDocument)"]
        WhatsApp["Enlace API de WhatsApp con Mensaje Estructurado"]
    end

    Web --> LocalWeb
    App --> LocalAndroid
    LocalWeb <-->|HTTP API libSQL| Turso
    LocalAndroid <-->|Ktor Client / libSQL| Turso
    Web --> PDF
    Web --> WhatsApp
    App --> PDF
    App --> WhatsApp
```

---

## Capacidades Principales

### 1. Cotizaciones Multi-Pieza por Proyecto
- **Folio y Proyecto Centralizado:** Cada cotización genera un folio consecutivo formal (`COT-AAAA-####`) asociado a un nombre de proyecto global (por ejemplo: "Gabinete Electrónico Industrial XH-128") y los datos del cliente.
- **Aislamiento Técnico por Pieza:** Cada pieza dentro del proyecto mantiene de forma independiente:
  - Nombre del modelo y número de unidades requeridas.
  - Asignación específica de impresora y filamento o resina (permitiendo mezclar tecnologías, marcas y materiales en el mismo pedido).
  - Masa en gramos y tiempo de impresión propio.
  - Tiempo de acabado manual (desoporte, lijado, ensamble) con cálculo por lote o por unidad.
  - Servicio de diseño y modelado 3D (horas estimadas, tarifa horaria y número de revisiones).
  - Dimensiones volumétricas (X, Y, Z en mm) y render visual capturado del STL.
  - Subtotal redondeado en centavos.
- **Pestaña de Resumen Global:** Vista unificada con el desglose tabular de todas las piezas, subtotales, peso total de material, horas acumuladas de impresión y balance financiero.

### 2. Motor de Costeo y Redondeo Exacto en Centavos
Para erradicar discrepancias financieras entre subtotales visibles y el total facturado, el sistema opera con aritmética de punto fijo en centavos enteros:

$$\text{Costo Material} = \text{Gramos} \times \left(1 + \frac{\text{Margen Merma}}{100}\right) \times \text{Costo por Gramo}$$

$$\text{Costo Máquina} = \text{Horas} \times \left(\text{Desgaste/hora} + \frac{\text{Watts} \times \text{Tarifa kWh}}{1000}\right)$$

$$\text{Mano de Obra} = \frac{\text{Minutos Acabado}}{60} \times \text{Tarifa Mano de Obra/hora}$$

$$\text{Costo Base Pieza} = (\text{Costo Material} + \text{Costo Máquina} + \text{Mano de Obra}) \times \text{Cantidad}$$

$$\text{Subtotal Pieza} = \operatorname{redondeo2dec}\left(\text{Costo Base Pieza} \times \left(1 + \frac{\text{Margen Ganancia}}{100}\right) + \text{Honorarios Diseño}\right)$$

$$\text{Total Cotizado} = \max\left(\sum \text{Subtotales} + \text{Cargo Preparación Pedido}, \text{Tarifa Mínima}\right)$$

$$\text{Saldo a Liquidar} = \text{Total Cotizado} - \text{Anticipo Registrado}$$

- **Sin diferencias de centavos:** La suma de las filas visibles equivale con precisión matemática al total, y el saldo restante coincide exactamente con la resta del anticipo.
- **Parámetros Editables en Catálogo:**
  - Tarifa horaria de mano de obra y acabado.
  - Cargo de preparación por pedido (laminación, preparación de cama y empaque cobrado una sola vez por orden).
  - Tarifa mínima de cobro para evitar cotizaciones por debajo del costo operativo del taller.
  - Margen de ganancia comercial configurable (hasta 300%).

### 3. Gestión y Cambio de Estado en Tiempo Real
Permite controlar el ciclo de vida de cada orden mediante un selector interactivo accesible desde las tarjetas del dashboard y desde la vista previa del comprobante:
- **Pendiente:** Cotización emitida en espera de aprobación.
- **Anticipo Pagado:** 50% recibido; proyecto ingresado a cola de manufactura.
- **En Impresión:** Producción activa en taller.
- **Listo para Entrega:** Piezas terminadas, inspeccionadas y listas para entrega o despacho.
- **Completada:** Liquidación saldada y orden entregada al cliente.

Al cambiar el estado, la actualización se refleja instantáneamente en la interfaz, se persiste en el almacenamiento local y se sincroniza en segundo plano con la base de datos Turso.

### 4. Visor 3D y Procesamiento de Mallas STL
- **Soporte de Archivos STL:** Decodificación de archivos STL en formato ASCII y Binario.
- **Cálculo de Propiedades Físicas:**
  - Caja delimitadora orientada (Bounding Box) en milímetros (X, Y, Z).
  - Cálculo del volumen de malla sellada en centímetros cúbicos ($cm^3$) mediante producto cruzado y divergencia de caras triangulares.
  - Estimación de masa proyectada en gramos según la densidad del polímero (PLA: 1.24 g/cm³, PETG: 1.27 g/cm³, ABS: 1.04 g/cm³, Resina: 1.10 g/cm³).
  - Estimación referencial de tiempo de impresión calibrada con la velocidad de extrusión (g/h) de la impresora seleccionada.
- **Captura de Render en Miniatura:** Renderizado WebGL/Canvas con iluminación de tres puntos y fondo neutro para ilustrar cada fila de la cotización formal.

### 5. Emisión de Comprobantes Ejecutivos (PDF e Impresión)
- **Hojas Optimizadas sin Duplicados:** Reglas `@media print` y control de saltos de página (`page-break-inside: avoid;`) diseñadas para ajustar cotizaciones cortas a 1 página exacta y distribuir proyectos extensos en hojas foliadas ("Página X de Y").
- **Encabezado Institucional:** Razón social del taller, giro, enlaces activos a WhatsApp y correo, fecha, folio y estado actual de la orden.
- **Tabla Detallada:** Miniatura 3D, nombre de pieza, dimensiones acotadas, material, tiempo estimado, unidades y subtotal.
- **Desglose Claro para el Cliente:** Exposición exclusiva de precios finales acordados (evitando revelar costos internos de merma o desgaste de maquinaria).
- **Integración con WhatsApp:** Redacción automatizada en lenguaje formal que respeta la concordancia gramatical en singular y plural (ej. "1 modelo / 1 unidad" frente a "3 modelos / 8 unidades") y enlaza el comprobante PDF.

### 6. Sincronización en la Nube con Turso (libSQL)
- Arquitectura Offline-First con sincronización en la nube mediante base de datos libSQL distribuida en Turso.
- Esquema de base de datos relacional:
  - `quotes`: Registros de cotizaciones, folios, cliente, estado, márgenes, anticipos y documento JSON con el detalle de piezas.
  - `printers`: Catálogo de impresoras (FDM CoreXY, FDM Estándar, Gran Formato y Resina SLA) con parámetros de consumo eléctrico (Watts), velocidad (g/h) y desgaste ($/h).
  - `materials`: Catálogo de insumos con marca, color, costo por bobina o litro y costo calculado por gramo.
  - `workshop_config`: Parámetros globales de contacto, ubicación, tarifas base y términos legales de garantía.

---

## Estructura del Repositorio

```text
├── Cotiza3D.apk                 # Binario compilado listo para instalar en Android
├── Iniciar_Cotiza3D_PC.bat      # Script de lanzamiento directo para Windows
├── README.md                    # Documentación técnica del proyecto
├── index.html                   # Entrada principal SPA para despliegues web
├── netlify.toml                 # Configuración de despliegue y enrutamiento en Netlify
├── pc/
│   ├── index.html               # Aplicación Web completa de escritorio
│   ├── Cotiza3D.png             # Isotipo y logotipo institucional
│   └── _redirects               # Reglas de redirección SPA
└── app/
    ├── build.gradle.kts         # Configuración de compilación Android
    └── src/main/kotlin/com/example/cotiza3d/
        ├── data/                # Modelos de datos, persistencia y repositorio
        ├── domain/              # Motor de cálculo financiero, renderizador STL y sync Turso
        ├── pdf/                 # Generador nativo de documentos PDF
        └── ui/                  # Vistas en Jetpack Compose (Dashboard, Quote, Receipt, Settings)
```

---

## Guía de Instalación y Ejecución

### Versión Web (PC y Servidores)
1. Clonar el repositorio:
   ```bash
   git clone https://github.com/Gamavg06/Cotiza3D.git
   cd Cotiza3D
   ```
2. Ejecución local:
   - En Windows, hacer doble clic en `Iniciar_Cotiza3D_PC.bat`.
   - Alternativamente, abrir `pc/index.html` en cualquier navegador web moderno (Google Chrome, Microsoft Edge, Mozilla Firefox o Brave).
3. Despliegue en la nube:
   - Compatible con Netlify, Vercel, Cloudflare Pages o cualquier servidor web estático.

### Versión Android (Dispositivos Móviles y Tablets)
1. Transferir el archivo `Cotiza3D.apk` al dispositivo o descargarlo directamente desde [este enlace](Cotiza3D.apk).
2. Habilitar la opción de instalación de aplicaciones de orígenes desconocidos en la configuración de seguridad del dispositivo.
3. Abrir el archivo `.apk` y completar la instalación.
4. Compilación desde código fuente:
   ```bash
   ./gradlew assembleDebug
   ```

---

## Datos Predeterminados del Taller

La plataforma incluye de manera predeterminada la identidad corporativa de **Taller 3D Maker Studio**:
- **Nombre Comercial:** Taller 3D Maker Studio
- **Contacto WhatsApp:** +52 276 100 9112
- **Correo Electrónico:** brandonvelazquezgalicia05@gmail.com
- **Ubicación:** Nopalucan de la Granja Puebla, México

Todos estos datos, junto con las tarifas de mano de obra, preparación, cobro mínimo y catálogo de materiales, pueden editarse y guardarse en cualquier momento desde el módulo de **Catálogo & Ajustes**.

---

## Licencia

Este proyecto está bajo la Licencia MIT. Consulte el archivo `LICENSE` para mayores detalles.
