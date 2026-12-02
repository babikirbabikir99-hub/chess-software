# Ajedrez Studio

Edición independiente de `chess-software` para Ingeniería de Software II, con una interfaz adaptable y reglas ampliadas. Dos personas entran con un código compartido y juegan desde sus navegadores. El servidor valida turnos y movimientos. Cada sala conserva sus jugadores y jugadas en un archivo de texto. El historial se puede consultar y reproducir como jugador o espectador.

## Ejecutar en IntelliJ IDEA

1. Abre el `pom.xml` de la raíz como proyecto Maven y selecciona un JDK 21 o posterior en **Project Structure → Project SDK**.
2. Ejecuta `software.ulpgc.chess.launcher.StudioMain`. Usa la raíz del proyecto como directorio de trabajo. Este punto de entrada arranca ambos servidores.
3. Abre `http://localhost:5180`. La interfaz usa el origen `localhost` para coincidir con la configuración del backend. El botón **Stop** de IntelliJ detiene ambos servidores.

Puedes ejecutar `BackendMain` y `FrontendMain` por separado para depurar cada aplicación.

### Ejecutar desde una terminal

Desde la raíz, compila con Maven y ejecuta el JAR. Su punto de entrada es `StudioMain`.

```powershell
mvn clean package
java -jar target/chess-software-1.0.0.jar
```

Para ejecutarlos por separado, usa una terminal para cada comando `java`.

```sh
java -cp target/chess-software-1.0.0.jar software.ulpgc.chess.bootstrap.BackendMain
java -cp target/chess-software-1.0.0.jar software.ulpgc.chess.web.FrontendMain
```

El backend usa el servidor HTTP del JDK. El frontend usa HTML, CSS y módulos JavaScript nativos. Ambas aplicaciones carecen de dependencias de ejecución externas. Maven descarga sus complementos de compilación y empaquetado la primera vez. Para la interfaz se necesita un navegador moderno.

### Configuración

Las variables se leen al iniciar cada aplicación. En IntelliJ se pueden indicar en **Run → Edit Configurations → Environment variables**.

| Aplicación | Variable | Valor predeterminado |
| --- | --- | --- |
| Backend | `CHESS_BACKEND_HOST` | `127.0.0.1` |
| Backend | `CHESS_BACKEND_PORT` | `8090` |
| Backend | `CHESS_FRONTEND_ORIGIN` | `http://localhost:5180` |
| Backend | `CHESS_DATA_DIR` | `data`, relativo al directorio de trabajo |
| Frontend | `CHESS_FRONTEND_HOST` | `127.0.0.1` |
| Frontend | `CHESS_FRONTEND_PORT` | `5180` |
| Frontend | `CHESS_API_URL` | `http://localhost:8090` |

Para jugar desde dos dispositivos en la misma red local, enlaza ambos servidores a `0.0.0.0`. Define el origen permitido con la dirección y el puerto desde los que ambos jugadores abrirán el frontend, y la URL de la API con la dirección del equipo que ejecuta el backend. Por ejemplo, en una red privada podrían ser `http://192.168.1.20:5180` y `http://192.168.1.20:8090`. Abre la misma URL del frontend desde ambos equipos.

## Jugar y reproducir una partida

1. Escribe un alias y pulsa **Crear sala**. Tendrás las blancas. Comparte el código o el enlace.
2. El segundo jugador abre el enlace o introduce el código, escribe su alias y pulsa **Unirme**. Tendrá las negras. Para simular ambos jugadores en un mismo equipo, usa un navegador normal y una ventana privada.
3. Pulsa una pieza propia y luego su destino. También puedes usar las flechas del teclado para recorrer las casillas y Enter para seleccionarlas. Las negras ven el tablero girado. Para enrocar, mueve el rey dos casillas hacia la torre. Al llevar un peón a la última fila, elige dama, torre, alfil o caballo.
4. Si tienes el código, **Ver sala** abre la partida en modo lectura salvo que ya tengas un asiento guardado en ese navegador. La hoja de movimientos se actualiza al consultar la sala.

### Reproducción como aportación del proyecto

Cada jugada del historial abre la posición inmediatamente posterior. Las flechas permiten retroceder hasta el tablero inicial y **En directo** vuelve a la posición actual. Así el espectador puede revisar una secuencia y el jugador puede estudiar una partida recuperada. La reproducción cambia la posición mostrada en el navegador, mientras el historial oficial sigue en el backend.

## Arquitectura

```text
Navegador                         Servidor Java                  Almacenamiento
UI → caso de uso → puerto HTTP ──→ API → caso de uso → puerto ──→ data/CODIGO.txt
                    ↑                   ↓
               HttpRooms          reglas y tablero

FrontendMain :5180 sirve HTML, JS, CSS y /config.
BackendMain :8090 ofrece /api/rooms. Ambos arrancan por separado.
```

### Organización del proyecto

Hay un solo proyecto Maven. Los dos servidores conservan puntos de entrada y puertos propios, también cuando se arrancan desde el mismo proceso. La estructura sigue las capas del proyecto de referencia y usa las implementaciones de Ajedrez Studio.

```text
src/main/java/software/ulpgc/chess/
├── domain/
│   ├── model/       Tablero, jugadores, sala y posición
│   ├── history/     Jugadas registradas
│   └── rules/       Legalidad y tablas
├── application/     Casos de uso de salas
├── ports/           Contratos de entrada y salida
├── adapters/        HTTP y persistencia de texto
├── bootstrap/       Punto de entrada del backend
├── web/             Punto de entrada del frontend
└── launcher/        Arranque conjunto
src/main/resources/web/   Aplicación web
src/test/java/            Comprobaciones de casos de uso y reglas
```

### Backend

- `src/main/java/software/ulpgc/chess/domain` divide el modelo y el historial de las reglas. `ChessRules` presenta las operaciones del dominio. `MoveLegality` comprueba la legalidad, `PositionTransition` construye la posición resultante y `DrawRules` detecta material insuficiente y repeticiones. `Position` conserva el turno, el derecho a enrocar, la casilla de captura al paso y el contador de medias jugadas.
- `ports/in/ChessRooms` declara crear, unir, consultar y jugar. `application/RoomService` coordina esos casos con el reloj, las reglas y el puerto `ports/out/RoomStore`.
- `adapters/http/RoomHttpHandler` traduce peticiones y respuestas HTTP. `adapters/persistence/TextRoomStore` guarda y recupera salas. `bootstrap/BackendMain` conecta las implementaciones.
- La validación de ajedrez y el protocolo HTTP tienen responsabilidades distintas. El servicio depende del contrato pequeño `RoomStore`. Se puede sustituir el almacenamiento por otro adaptador que preserve ese contrato, como `MemoryStore` en la prueba.

### Frontend

- `src/main/resources/web/domain/board.js` representa casillas, colores y posiciones del historial.
- `application/room-session.js` contiene los casos de interacción. Declara los puertos `RoomGateway` y `SeatStore` mediante JSDoc y los recibe en el constructor.
- `adapter/in/dom-view.js` traduce clics y teclado en acciones y dibuja el estado. `adapter/out/http-rooms.js` implementa el puerto remoto, y `adapter/out/browser-seats.js` guarda las sesiones locales. `main.js` ensambla estas piezas. Un objeto con los métodos de `RoomGateway` permite probar `RoomSession` con respuestas simuladas.

## Modelo y persistencia

| Modelo | Datos |
| --- | --- |
| Jugador | Alias y UUID de sesión. Cada asiento se asigna a un color. |
| Sala / partida | Código de ocho caracteres hexadecimales, fecha UTC, asiento de blancas, asiento opcional de negras e historial ordenado. Cada sala representa una partida. |
| Jugada | Casillas de origen y destino, fecha UTC, promoción opcional y posición resultante en memoria. |
| Estado | Espera, juego, jaque, mate, ahogado o tablas automáticas calculados a partir de la posición y el historial. En mate gana el color contrario al turno actual. |

Cada archivo `data/CODIGO.txt` usa UTF-8 y columnas separadas por tabuladores. Empieza por `CHESS-ROOM-1`, código y fecha. Le siguen `WHITE` y, al unirse el rival, `BLACK`, cada uno con el UUID de sesión y el alias. Cada línea `MOVE` guarda origen, destino, fecha y, si el jugador eligió una promoción, su abreviatura `Q`, `R`, `B` o `N`. Al cargar el archivo se reconstruyen las posiciones desde el tablero inicial. El UUID permite restablecer el asiento tras reiniciar el backend si sigue guardado en el navegador. Los archivos de datos están excluidos por `.gitignore`.

El adaptador escribe primero un archivo temporal y lo reemplaza mediante un movimiento atómico dentro del mismo directorio. La aplicación serializa las operaciones de sala dentro de una instancia. Se requiere un sistema de archivos compatible con ese reemplazo. Usa un solo backend por directorio de datos.

## Contrato HTTP

Los POST envían `application/x-www-form-urlencoded`. Las respuestas son `text/plain; charset=UTF-8`. El código se acepta en mayúsculas o minúsculas.

| Método y ruta | Entrada | Éxito |
| --- | --- | --- |
| `POST /api/rooms` | `name`, alias de hasta 30 caracteres | `201`, sesión de blancas y sala |
| `POST /api/rooms/{code}/join` | `name` | `200`, sesión de negras y sala |
| `GET /api/rooms/{code}` | Código de sala | `200`, estado e historial |
| `POST /api/rooms/{code}/moves` | `Authorization: Bearer <UUID>`, más `from`, `to`, `ply` y el campo opcional `promotion` | `200`, estado e historial actualizados |

`ply` es el número de jugadas que el cliente ya conoce. Si ese número quedó desactualizado, la operación se rechaza para evitar que una petición antigua se aplique a una posición nueva.

Cada respuesta exitosa contiene registros separados por saltos de línea, con campos separados por tabuladores. Los corchetes angulares indican valores de ejemplo.

```text
SESSION	<uuid>	<White o Black>
ROOM	<código>	<fecha ISO-8601>	<estado>	<turno>	<alias blancas>	<alias negras o vacío>
INITIAL	<64 símbolos del tablero inicial>
MOVE	<origen>	<destino>	<fecha ISO-8601>	<64 símbolos del tablero resultante>	<promoción o vacío>
```

`SESSION` aparece solo al crear o unirse. Hay un `MOVE` por jugada. `promotion` acepta `Q`, `R`, `B` o `N`. Si se omite al coronar desde un cliente anterior, el backend corona a dama. El alfabeto del tablero es `PNBRQK` para blancas y `pnbrqk` para negras, con `.` para huecos, recorriendo de `a8` a `h8` y bajando fila a fila. Los estados de la API son `WAITING`, `PLAYING`, `CHECK`, `CHECKMATE`, `STALEMATE`, `DRAW_MATERIAL`, `DRAW_REPETITION` y `DRAW_75_MOVES`.

Los errores llevan un mensaje legible. `400` cubre datos incompletos o jugadas ilegales, `403` una sesión inválida, `404` una sala inexistente, `405` un método incorrecto y `409` sala llena, turno incorrecto, partida cerrada o versión desactualizada. `500` indica un error de almacenamiento. El frontend consulta la sala cada 1,5 segundos, indica si pierde conexión con el servidor y retoma las consultas al recuperarla.

## Reglas y límites

| Referencia de las leyes adjuntas | Aplicación en Studio |
| --- | --- |
| 3.2–3.9 | Movimiento, captura, bloqueo, protección del rey, enroque a ambos flancos, captura al paso inmediata y promoción a elección. |
| 5.1.1 y 5.2.1 | Fin inmediato por jaque mate o ahogado. |
| 5.2.2 | Detección de los casos habituales de material insuficiente. Se cubren rey contra rey, rey y caballo contra rey y posiciones donde solo quedan reyes y alfiles de casillas del mismo color. |
| 9.6.1 y 9.6.2 | Fin automático por quinta repetición o 75 jugadas por bando sin captura ni movimiento de peón. El jaque mate tiene prioridad. |

La repetición compara tablero, turno, derecho a enrocar y captura al paso cuando esta es legal. Quedan fuera las reclamaciones de tablas por triple repetición o 50 jugadas, las demás posiciones muertas, el acuerdo de tablas, el abandono, el reloj y los procedimientos de torneo. El protocolo usa coordenadas e historial navegable.

El código permite leer la sala a quien lo conoce. El UUID del asiento autoriza las jugadas y se guarda en el navegador. La consulta periódica detecta pérdida de conexión con el servidor. El servidor admite una instancia por directorio de datos.

## Verificación

La comprobación de casos de uso usa un repositorio en memoria y un reloj fijo. Tras compilar con Maven, ejecútala desde la raíz en Windows. En macOS o Linux cambia el separador del classpath de `;` a `:`.

```powershell
java -cp "target/classes;target/test-classes" software.ulpgc.chess.RoomServiceCheck
java -cp "target/classes;target/test-classes" software.ulpgc.chess.StudioRulesCheck target/studio-test-data
```

La comprobación valida salas, turnos, autorización, jugadas antiguas, movimientos ilegales, capturas, peón, jaque mate y ahogado. Termina con el mensaje `Verificación del dominio y los casos de uso completada.`

La verificación de navegador abrió dos sesiones independientes, creó una sala, unió al segundo jugador, rechazó `e2 → e5` y registró `d2 → d4`, `d7 → d5` y `c1 → f4`. Luego retrocedió a la posición 2, paró el servidor, comprobó el aviso de desconexión y lo reinició conservando el directorio de datos. El historial permaneció idéntico. En una segunda partida, se eligió un caballo en el diálogo de promoción y se comprobó que aparecía en ambos navegadores. También se probó la vista móvil a 390 píxeles. En la primera partida, las negras recargaron el navegador y pudieron jugar `a7 → a6`. También se comprobaron las respuestas `403`, `404` y `409` mediante HTTP.

### Capturas

**Sala creada y a la espera del segundo jugador**

![Sala abierta con su código](docs/capturas/sala.png)

**Tablero en directo con ambos jugadores**

![Tablero con dos jugadores y movimientos registrados](docs/capturas/tablero.png)

**Historial en modo reproducción**

![Reproducción de la posición 2 de 3](docs/capturas/historial.png)

**Selector de promoción y vista móvil**

[Selector de promoción](docs/capturas/promocion.png) · [Tablero en móvil](docs/capturas/movil.png)

## Guion para la exposición

**En una frase.** Ajedrez Studio permite jugar en dos navegadores y guardar las jugadas. El navegador presenta el tablero, el servidor decide qué movimientos son legales y el adaptador de persistencia guarda el historial.

### Qué enseñar en tres minutos

1. **Arranque.** Ejecuta `StudioMain`, abre [el tablero local](http://localhost:5180) y crea una sala. Abre otra sesión de navegador y únete con el código. Muestra los dos jugadores.
2. **Una jugada.** Mueve el peón blanco de `e2` a `e4` y enseña cómo aparece en ambos tableros. Abre `RoomService.play` para explicar qué ocurre en el servidor.
3. **Historial.** Selecciona una jugada anterior y vuelve a **En directo**. Enseña dónde se guarda la partida en `data` sin exponer los UUID de sesión. Puedes reiniciar el servidor y volver a abrir la sala para demostrar la persistencia.

### Qué pasa cuando mueves el peón

| Paso | Archivo o clase | Qué explicar |
| --- | --- | --- |
| 1. Selección | `dom-view.js` y `room-session.js` | La vista convierte los clics en casillas. El caso de uso del navegador pide registrar la jugada a través de su puerto `RoomGateway`. |
| 2. Petición HTTP | `http-rooms.js` y `RoomHttpHandler` | Un adaptador envía origen, destino y número de jugadas. El otro interpreta la petición y llama al puerto de entrada `ChessRooms`. |
| 3. Sala | `RoomService.play` | Carga la sala, comprueba quién juega, su turno y si la posición sigue siendo la esperada. |
| 4. Ajedrez | `ChessRules` | `MoveLegality` comprueba que el peón pueda avanzar y que su rey quede a salvo. `PositionTransition` crea el tablero nuevo y cambia el turno. |
| 5. Guardado | `RoomStore` y `TextRoomStore` | El caso de uso guarda la jugada a través del puerto de salida. El adaptador escribe el archivo y el segundo navegador recibe el historial en su siguiente consulta. |

En la arquitectura hexagonal, **el dominio y los casos de uso quedan en el centro**. En el código, `RoomHttpHandler` depende de `ChessRooms` y `RoomService` depende de `RoomStore`. `BackendMain` elige el adaptador concreto y conecta las piezas al arrancar. Para enseñar esa dirección, abre el constructor de `RoomService` y busca el tipo de su primer parámetro.

### Cómo se ve SOLID en el código

| Principio | Ejemplo que puedes señalar |
| --- | --- |
| **S · Responsabilidad única** | Los cambios del protocolo HTTP van en `RoomHttpHandler`. Los cambios sobre qué jugadas son legales van en el dominio. El guardado en texto se concentra en `TextRoomStore`. |
| **O · Abierto a extensión** | Puedes añadir otro almacenamiento implementando `RoomStore` y conectarlo en `BackendMain`. Los casos de uso se conservan. |
| **L · Sustitución de Liskov** | `RoomServiceCheck` sustituye `TextRoomStore` por `MemoryStore`. Ambos deben permitir buscar una sala por código y recuperar lo que se guardó. |
| **I · Segregación de interfaces** | `RoomStore` expone solo `find` y `save`. En el navegador, `RoomGateway` expone las operaciones de sala y `SeatStore` las de sesión local. |
| **D · Inversión de dependencias** | `RoomService` recibe un `RoomStore` en su constructor. El puerto pertenece al núcleo de la aplicación y el adaptador concreto lo implementa. |

## Apuntes de la asignatura

| Material | Dónde se aplica |
| --- | --- |
| Fundamentos de la OO y Definición de clases | `Room`, `Position`, `Move` y `Player` expresan entidades y valores del juego con contratos explícitos. |
| Abstracción y diseño por contrato | `ChessRooms` declara las operaciones. `ChessRules.play` valida antes de devolver una posición nueva. |
| Cohesión y SRP, Modularidad y acoplamiento, y Fundamentos, principios y patrones de diseño | El dominio decide la legalidad. `RoomService` coordina. Los adaptadores traducen HTTP y almacenan texto, y el arranque inyecta el puerto de persistencia. |
| Polimorfismo y Patrones estructurales | `TextRoomStore` y el doble de prueba se sustituyen a través de `RoomStore`. HTTP, DOM y archivos usan adaptadores. |
| Patrones creacionales | `Position.initial()` y `Player.register()` son fábricas estáticas con nombres significativos. |
| Patrones de comportamiento | El caso de uso del frontend comunica cambios a la vista mediante una función observadora. |
| Clases internas | `Position.Castling` y `Move.Promotion` se declaran como tipos anidados del concepto que describen. |
| Gestión de la memoria en Java | Los tableros son inmutables y las listas se copian al crear una nueva sala lógica. Los recursos HTTP se gestionan con `try` con recursos. El historial crece con las jugadas. |
| Streams | `Room.positions()` recorre las posiciones y `DrawRules` filtra las posiciones equivalentes para detectar repeticiones. |
| Proyecto de ajedrez, guía general y Leyes-2017 | Salas, persistencia, contrato, pruebas, capturas y alcance de reglas se explican en las secciones anteriores. |
