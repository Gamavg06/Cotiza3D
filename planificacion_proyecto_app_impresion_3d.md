# Planificación del Proyecto: Aplicación Profesional de Cotización y Comprobantes para Impresión 3D

## 1. Visión General del Proyecto

Desarrollar una aplicación móvil nativa para Android (en Kotlin) orientada a talleres, emprendedores y makers de impresión 3D. La app permite calcular de forma exacta el costo de producción, adjuntar fotografías de referencia de las piezas, gestionar pedidos y emitir comprobantes/cotizaciones digitales en formato PDF con diseño ejecutivo, listos para compartir al instante por WhatsApp o correo electrónico.

---

## 2. Requisitos del Sistema

### 2.1 Requisitos Funcionales

* **Gestión de Clientes:**
  * Registro rápido y agenda de clientes (Nombre, Teléfono con acceso directo a WhatsApp, Correo, Notas).
* **Catálogo de Materiales y Perfiles:**
  * Base de datos local de bobinas/filamentos (Marca, Tipo: PLA, PETG, ABS, TPU, Resina, Costo por rollo, Peso en gramos).
  * Perfil de consumo de máquinas (Potencia en Watts, costo de amortización por hora).
* **Motor de Cotización Multi-ítem:**
  * Posibilidad de añadir múltiples piezas dentro de un mismo pedido/cotización.
  * Consumo de filamento ($g$), tiempo estimado ($horas/minutos$).
  * Factor de desperdicio y fallo (% de seguridad para purgas, soportes y errores).
  * Costos de servicios adicionales (Diseño CAD, post-procesado, lijado, pintura, insertos metálicos, ensamble).
  * Control de **Anticipo recibido** (ej. 50%) y **Saldo pendiente**.
* **Adjunto de Fotografías de la Pieza (Opcional):**
  * Pantalla o sección previa a la emisión del comprobante para capturar o seleccionar fotos (render 3D, laminado en slicer o pieza física).
  * Selector nativo de imágenes (`AndroidX ActivityResultContracts.PickVisualMedia` o captura de cámara).
  * Previsualización interactiva, recorte/optimización de peso y renderizado en miniatura dentro del PDF final.
* **Generación de Comprobantes Ejecutivos (PDF):**
  * Folio único autoincremental con formato formal (ej. `COT-2026-0001`).
  * Logotipo del taller, datos de contacto y redes sociales.
  * Tabla limpia y desglosada por ítem, material y acabados.
  * Inclusión de fotografía(s) de la pieza para evitar confusiones con el cliente.
  * **Código QR dinámico** de cobro (transferencia, alias, SPEI o link de contacto).
  * Términos y condiciones breves (días de vigencia de la cotización, política de garantía y tiempos de entrega).
* **Integración y Compartición Rápida:**
  * Enlace directo para compartir vía `Intent` a WhatsApp con mensaje de cortesía predefinido y el archivo PDF adjunto.

### 2.2 Requisitos de Diseño Visual y UX (Estándar Profesional)

* **Design System (Material Design 3):**
  * Paleta visual moderna y técnica: tonos grafito/pizarra (`Slate`) con acentos vibrantes en naranja técnico (`Safety Orange`) o cian neón.
  * Soporte completo para **Modo Claro** y **Modo Oscuro** automático.
  * Tipografía con jerarquía clara y numérica monoespaciada para cantidades monetarias y pesos.
* **Calculadora en Vivo (Live Breakdown Card):**
  * Tarjeta interactiva en la parte superior/flotante que actualiza al instante el costo de material, energía, margen y total conforme el usuario escribe.
* **Chips y Controles Rápidos:**
  * Botones de incremento ágil (`+10g`, `+50g`, `+1h`, `+5h`) y selección directa de diámetros de boquilla (0.4mm, 0.6mm).
* **Feedback y Microinteracciones:**
  * Respuesta háptica ligera al agregar ítems o calcular, animaciones suaves al transicionar entre el formulario y la vista previa del comprobante.
* **Persistencia Local Offline First:**
  * Funcionamiento 100% autónomo sin requerir internet para calcular ni generar PDFs.

---

## 3. Arquitectura y Tecnologías Propuestas

* **Plataforma y Lenguaje:** Android Nativo en **Kotlin**.
* **Interfaz de Usuario (UI):** **Jetpack Compose** + Material Design 3.
* **Patrón de Arquitectura:** Clean Architecture + **MVVM** (Model-View-ViewModel) con Unidirectional Data Flow (UDF).
* **Base de Datos Local:** **Room Database** (SQLite) con soporte para relaciones uno a muchos (Cotización ➔ Ítems).
* **Manejo de Imágenes:** `Coil` para Compose (carga y caché eficiente de fotos) + Android Storage / Scoped Storage para resguardo local de fotos.
* **Generación de Documentos:** Android `PdfDocument` API o biblioteca vectorial para renders nítidos en tamaño A4 / Carta.
* **Concurrencia y Estado:** Kotlin Coroutines + `StateFlow` / `SharedFlow`.
* **Inyección de Dependencias:** **Hilt** (Google standard).

---

## 4. Estructura de Datos (Modelos Base en Kotlin)

### Configuración del Taller (Datos de Marca para el Comprobante)

```kotlin
@Entity(tableName = "configuracion_taller")
data class ConfiguracionTaller(
    @PrimaryKey val id: Int = 1,
    val nombreNegocio: String,
    val telefonoContacto: String,
    val correoContacto: String?,
    val logoUri: String?, // Imagen del logo para el PDF
    val datosBancariosQR: String?, // Texto o enlace codificado en el QR
    val costoKwhDefecto: Double = 0.15,
    val porcentajeDesperdicioDefecto: Double = 8.0, // 8% por fallos/soportes
    val terminosGarantia: String = "Cotización válida por 15 días. Se requiere 50% de anticipo."
)
```

### Catálogo de Materiales

```kotlin
@Entity(tableName = "materiales")
data class Material(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val marca: String,
    val tipo: String, // PLA, PETG, ABS, TPU, Resina
    val color: String,
    val costoBobina: Double,
    val pesoGramosBobina: Double = 1000.0 // 1kg por defecto
) {
    val costoPorGramo: Double get() = if (pesoGramosBobina > 0) costoBobina / pesoGramosBobina else 0.0
}
```

### Cotización Principal y Relación con Cliente

```kotlin
enum class EstadoCotizacion {
    BORRADOR,
    ENVIADA,
    ANTICIPO_PAGADO,
    EN_PRODUCCION,
    LISTO_ENTREGA,
    COMPLETADA,
    CANCELADA
}

@Entity(tableName = "cotizaciones")
data class Cotizacion(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val folio: String, // Ej: COT-2026-0001
    val clienteId: String,
    val fechaCreacion: Long = System.currentTimeMillis(),
    val porcentajeMargenGanancia: Double = 40.0,
    val montoAnticipo: Double = 0.0,
    val estado: EstadoCotizacion = EstadoCotizacion.BORRADOR,
    val notasAdicionales: String? = null
)
```

### Ítem / Pieza de la Cotización (Incluye Fotos Opcionales)

```kotlin
@Entity(
    tableName = "items_cotizacion",
    foreignKeys = [
        ForeignKey(
            entity = Cotizacion::class,
            parentColumns = ["id"],
            childColumns = ["cotizacionId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ItemCotizacion(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val cotizacionId: String,
    val nombrePieza: String,
    val cantidad: Int = 1,
    val materialId: String,
    val gramosMaterial: Double,
    val tiempoImpresionHoras: Double,
    val costoServiciosExtra: Double = 0.0, // Diseño CAD, post-procesado, etc.
    val porcentajeFalloSeguridad: Double = 10.0, // 10% margen de error
    val fotosUris: List<String> = emptyList() // URIs locales de fotos de la pieza
)
```

---

## 5. Fórmulas Matemáticas de Costeo Profesional

El costo real de cada pieza no solo depende del plástico, sino también del desgaste y el factor de seguridad:

### 1. Costo de Material con Desperdicio:
$$
\text{Costo Material} = \left(\text{Gramos} \times \left(1 + \frac{\%\text{ Desperdicio}}{100}\right)\right) \times \text{Costo/g}
$$

### 2. Costo Energético y Desgaste de Máquina:
$$
\text{Costo Máquina} = \text{Horas} \times \left( \left(\frac{\text{Potencia (W)}}{1000} \times \text{Costo kWh}\right) + \text{Depreciación Horaria} \right)
$$

### 3. Subtotal por Pieza y Margen de Utilidad:
$$
\text{Costo Base} = \text{Costo Material} + \text{Costo Máquina} + \text{Costos Extra}
$$
$$
\text{Precio Venta Ítem} = \text{Costo Base} \times \left(1 + \frac{\%\text{ Margen}}{100}\right) \times \text{Cantidad}
$$

### 4. Resumen Final de la Cotización:
$$
\text{Total Cotización} = \sum \text{Precio Venta Ítems}
$$
$$
\text{Saldo Pendiente} = \text{Total Cotización} - \text{Monto Anticipo}
$$

---

## 6. Flujo de Usuario y Pantalla de Fotos (Paso Previo al Comprobante)

```mermaid
flowchart TD
    A["1. Formulario de Cotización (Piezas, Materiales, Tiempos)"] --> B["2. Pantalla de Revisión y Fotos de Piezas (Opcional)"]
    B -->|Capturar con Cámara o Elegir de Galería| C["Previsualización y Recorte de Fotos"]
    C --> D["3. Vista Previa Interactiva del Comprobante"]
    B -->|Omitir Fotos| D
    D --> E["4. Exportar PDF con Folio, Fotos y QR"]
    E --> F["5. Enviar por WhatsApp / Compartir"]
```

1. **Paso 1: Cálculo:** Se añaden las piezas con sus pesos, horas y materiales.
2. **Paso 2: Adjuntar Fotografías (Opcional):**
   * El usuario ve una tarjeta por cada pieza cotizada.
   * Botón para añadir foto mediante el selector moderno de Android (`PhotoPicker` / Cámara).
   * Carrusel de miniaturas con botón para eliminar o reordenar.
   * Si no desea fotos, puede pulsar directamente **"Continuar a Comprobante"**.
3. **Paso 3: Vista Previa del PDF:** Visualización exacta del comprobante antes de emitirlo.
4. **Paso 4: Envío Inmediato:** Botón flotante para generar el archivo y abrir WhatsApp con el mensaje y PDF listos.

---

## 7. Cronograma de Desarrollo Actualizado

| Fase | Tarea Principal | Entregable Clave |
| :--- | :--- | :--- |
| **Fase 1: Core & Lógica** | Setup de arquitectura MVVM, Room Database y motor matemático de costeo. | Modelos, DAOs y ViewModels con pruebas unitarias de cálculo. |
| **Fase 2: UI Jetpack Compose** | Pantallas de cotización con Live Card, selectores rápidos y modo oscuro/claro. | Interfaz fluida y reactiva en Material Design 3. |
| **Fase 3: Fotos & Media** | Implementación del selector de imágenes (cámara/galería), almacenamiento interno seguro y miniaturas con Coil. | Módulo interactivo de fotos opcionales previo a emitir comprobante. |
| **Fase 4: Motor de PDF Ejecutivo** | Diseño de la plantilla PDF profesional (encabezado corporativo, fotos de piezas, tabla de importes, QR de pago). | Generador nativo de documentos PDF de alta fidelidad. |
| **Fase 5: Compartir & Clientes** | Enlace directo con WhatsApp (Intent), historial de comprobantes por cliente y configuración de tarifas. | App completa lista para producción y uso real en taller. |

---

## 8. Próximos Pasos Inmediatos

1. Inicializar la estructura base del proyecto Android en Kotlin con Jetpack Compose.
2. Crear los esquemas de Room Database para materiales, clientes, cotizaciones e ítems con fotos.
3. Diseñar el prototipo del comprobante PDF para definir la cuadrícula visual y ubicación de las fotografías.
