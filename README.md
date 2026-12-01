# chess-software

Sistema de salas de ajedrez para Ingeniería de Software II. Dos personas entran con un código compartido y juegan desde sus navegadores. El servidor valida turnos y movimientos. Cada sala conserva sus jugadores y jugadas en un archivo de texto. El historial se puede consultar y reproducir como jugador o espectador.

## Ejecutar en IntelliJ IDEA

1. Abre el `pom.xml` de la raíz como proyecto Maven y selecciona un JDK 21 o posterior en **Project Structure → Project SDK**.
2. Ejecuta `software.ulpgc.chess.bootstrap.BackendMain` del módulo `backend`. Usa la raíz del proyecto como directorio de trabajo.
3. Ejecuta `software.ulpgc.chess.web.FrontendMain` del módulo `frontend`.
4. Abre `http://localhost:5173`. La interfaz usa el origen `localhost` para coincidir con la configuración del backend.

### Ejecutar desde una terminal

Desde la raíz, compila con Maven. Ejecuta cada comando `java` en su propia terminal.

```sh
mvn clean package
java -cp backend/target/chess-backend-1.0.0.jar software.ulpgc.chess.bootstrap.BackendMain
java -cp frontend/target/chess-frontend-1.0.0.jar software.ulpgc.chess.web.FrontendMain
```

El backend usa el servidor HTTP del JDK. El frontend usa HTML, CSS y módulos JavaScript nativos. Ambos módulos carecen de dependencias de ejecución externas. Maven descarga sus complementos de compilación y empaquetado la primera vez. Para la interfaz se necesita un navegador moderno.

### Configuración

Las variables se leen al iniciar cada aplicación. En IntelliJ se pueden indicar en **Run → Edit Configurations → Environment variables**.

| Aplicación | Variable | Valor predeterminado |
| --- | --- | --- |
| Backend | `CHESS_BACKEND_HOST` | `127.0.0.1` |
| Backend | `CHESS_BACKEND_PORT` | `8080` |
| Backend | `CHESS_FRONTEND_ORIGIN` | `http://localhost:5173` |
| Backend | `CHESS_DATA_DIR` | `data`, relativo al directorio de trabajo |
| Frontend | `CHESS_FRONTEND_HOST` | `127.0.0.1` |
| Frontend | `CHESS_FRONTEND_PORT` | `5173` |
| Frontend | `CHESS_API_URL` | `http://localhost:8080` |

Para jugar desde dos dispositivos en la misma red local, enlaza ambos servidores a `0.0.0.0`. Define el origen permitido con la dirección y el puerto desde los que ambos jugadores abrirán el frontend, y la URL de la API con la dirección del equipo que ejecuta el backend. Por ejemplo, en una red privada podrían ser `http://192.168.1.20:5173` y `http://192.168.1.20:8080`. Abre la misma URL del frontend desde ambos equipos.

## Jugar y reproducir una partida

1. Escribe un alias y pulsa **Crear sala**. Tendrás las blancas. Comparte el código o el enlace.
2. El segundo jugador abre el enlace o introduce el código, escribe su alias y pulsa **Unirme**. Tendrá las negras. Para simular ambos jugadores en un mismo equipo, usa un navegador normal y una ventana privada.
3. Pulsa una pieza propia y luego su destino. También puedes usar las flechas del teclado para recorrer las casillas y Enter para seleccionarlas. Las negras ven el tablero girado.
4. Si tienes el código, **Ver sala** abre la partida en modo lectura salvo que ya tengas un asiento guardado en ese navegador. La hoja de movimientos se actualiza al consultar la sala.

### Reproducción como aportación del proyecto

Cada jugada del historial abre la posición inmediatamente posterior. Las flechas permiten retroceder hasta el tablero inicial y **En directo** vuelve a la posición actual. Así el espectador puede revisar una secuencia y el jugador puede estudiar una partida recuperada. La reproducción cambia la posición mostrada en el navegador, mientras el historial oficial sigue en el backend.

## Arquitectura

```text
Navegador                         Servidor Java                  Almacenamiento
UI → caso de uso → puerto HTTP ──→ API → caso de uso → puerto ──→ data/CODIGO.txt
                    ↑                   ↓
               HttpRooms          reglas y tablero

FrontendMain :5173 sirve HTML, JS, CSS y /config.
BackendMain :8080 ofrece /api/rooms. Ambos arrancan por separado.
```

### Backend

- `backend/src/main/java/software/ulpgc/chess/domain` contiene `Board`, `Square`, `Room`, `Player`, `Move` y `ChessRules`. El modelo de tablero se adaptó de los ZIP de partida.
- `application/port/in/ChessRooms` declara crear, unir, consultar y jugar. `application/RoomService` coordina esos casos con el reloj, las reglas y el puerto `application/port/out/RoomStore`.
- `adapter/in/http/RoomHttpHandler` traduce peticiones y respuestas HTTP. `adapter/out/file/TextRoomStore` guarda y recupera salas. `bootstrap/BackendMain` conecta las implementaciones.
- La validación de ajedrez y el protocolo HTTP tienen responsabilidades distintas. El servicio depende del contrato pequeño `RoomStore`. Se puede sustituir el almacenamiento por otro adaptador que preserve ese contrato, como `MemoryStore` en la prueba.

### Frontend

- `frontend/src/main/resources/web/domain/board.js` representa casillas, colores y posiciones del historial.
- `application/room-session.js` contiene los casos de interacción. Declara los puertos `RoomGateway` y `SeatStore` mediante JSDoc y los recibe en el constructor.
- `adapter/in/dom-view.js` traduce clics y teclado en acciones y dibuja el estado. `adapter/out/http-rooms.js` implementa el puerto remoto, y `adapter/out/browser-seats.js` guarda las sesiones locales. `main.js` ensambla estas piezas. Un objeto con los métodos de `RoomGateway` permite probar `RoomSession` con respuestas simuladas.

## Modelo y persistencia

| Modelo | Datos |
| --- | --- |
| Jugador | Alias y UUID de sesión. Cada asiento se asigna a un color. |
| Sala / partida | Código de ocho caracteres hexadecimales, fecha UTC, asiento de blancas, asiento opcional de negras e historial ordenado. Cada sala representa una partida. |
| Jugada | Casillas de origen y destino, fecha UTC y posición resultante en memoria. |
| Estado | Turno por paridad del historial. Espera, juego, jaque, mate o ahogado calculados a partir de la sala y del tablero. En mate gana el color contrario al turno actual. |

Cada archivo `data/CODIGO.txt` usa UTF-8 y columnas separadas por tabuladores. Empieza por `CHESS-ROOM-1`, código y fecha. Le siguen `WHITE` y, al unirse el rival, `BLACK`, cada uno con el UUID de sesión y el alias. Cada línea `MOVE` guarda origen, destino y fecha. Al cargar el archivo se reconstruyen las posiciones desde el tablero inicial. El UUID permite restablecer el asiento tras reiniciar el backend si sigue guardado en el navegador. Los archivos de datos están excluidos por `.gitignore`.

El adaptador escribe primero un archivo temporal y lo reemplaza mediante un movimiento atómico dentro del mismo directorio. La aplicación serializa las operaciones de sala dentro de una instancia. Se requiere un sistema de archivos compatible con ese reemplazo. Usa un solo backend por directorio de datos.

## Contrato HTTP

Los POST envían `application/x-www-form-urlencoded`. Las respuestas son `text/plain; charset=UTF-8`. El código se acepta en mayúsculas o minúsculas.

| Método y ruta | Entrada | Éxito |
| --- | --- | --- |
| `POST /api/rooms` | `name`, alias de hasta 30 caracteres | `201`, sesión de blancas y sala |
| `POST /api/rooms/{code}/join` | `name` | `200`, sesión de negras y sala |
| `GET /api/rooms/{code}` | Código de sala | `200`, estado e historial |
| `POST /api/rooms/{code}/moves` | `Authorization: Bearer <UUID>`, más `from`, `to` y `ply` | `200`, estado e historial actualizados |

`ply` es el número de jugadas que el cliente ya conoce. Si ese número quedó desactualizado, la operación se rechaza para evitar que una petición antigua se aplique a una posición nueva.

Cada respuesta exitosa contiene registros separados por saltos de línea, con campos separados por tabuladores. Los corchetes angulares indican valores de ejemplo.

```text
SESSION	<uuid>	<White o Black>
ROOM	<código>	<fecha ISO-8601>	<estado>	<turno>	<alias blancas>	<alias negras o vacío>
INITIAL	<64 símbolos del tablero inicial>
MOVE	<origen>	<destino>	<fecha ISO-8601>	<64 símbolos del tablero resultante>
```

`SESSION` aparece solo al crear o unirse. Hay un `MOVE` por jugada. El alfabeto del tablero es `PNBRQK` para blancas y `pnbrqk` para negras, con `.` para huecos, recorriendo de `a8` a `h8` y bajando fila a fila. Los estados de la API son `WAITING`, `PLAYING`, `CHECK`, `CHECKMATE` y `STALEMATE`.

Los errores llevan un mensaje legible. `400` cubre datos incompletos o jugadas ilegales, `403` una sesión inválida, `404` una sala inexistente, `405` un método incorrecto y `409` sala llena, turno incorrecto, partida cerrada o versión desactualizada. `500` indica un error de almacenamiento. El frontend consulta la sala cada 1,5 segundos, indica si pierde conexión con el servidor y retoma las consultas al recuperarla.

## Reglas y límites

- Se validan los turnos, el movimiento de las seis piezas, el doble paso inicial, las capturas, el bloqueo de trayectorias y la seguridad del rey. Se reconoce jaque, mate y ahogado según el conjunto de reglas implementado. El peón se corona automáticamente a dama.
- Quedan fuera el enroque, la captura al paso, la promoción a otras piezas y las demás causas de tablas. La partida está pensada para dos jugadores humanos.
- El código permite leer la sala a quien lo conoce. El UUID del asiento autoriza las jugadas y se guarda en el navegador. La aplicación usa HTTP local y está preparada para una demostración académica. La consulta periódica detecta pérdida de conexión con el servidor, sin seguimiento de presencia individual.

## Verificación

La comprobación de casos de uso usa un repositorio en memoria y un reloj fijo. Tras compilar con Maven, ejecútala desde la raíz en Windows. En macOS o Linux cambia el separador del classpath de `;` a `:`.

```powershell
java -cp "backend/target/classes;backend/target/test-classes" software.ulpgc.chess.RoomServiceCheck
```

La comprobación valida salas, turnos, autorización, jugadas antiguas, movimientos ilegales, capturas, peón, jaque mate y ahogado. Termina con el mensaje `Verificación del dominio y los casos de uso completada.`

La verificación de navegador abrió dos sesiones independientes, creó una sala, unió al segundo jugador, rechazó `e2 → e5` y registró `d2 → d4`, `d7 → d5` y `c1 → f4`. Luego retrocedió a la posición 2, paró el servidor, comprobó el aviso de desconexión y lo reinició conservando el directorio de datos. El historial permaneció idéntico. Las negras recargaron el navegador y pudieron jugar `a7 → a6`. También se comprobaron las respuestas `403`, `404` y `409` mediante HTTP.

### Capturas

**Sala creada y a la espera del segundo jugador**

![Sala abierta con su código](docs/capturas/sala.png)

**Tablero en directo con ambos jugadores**

![Tablero con dos jugadores y movimientos registrados](docs/capturas/tablero.png)

**Historial en modo reproducción**

![Reproducción de la posición 2 de 3](docs/capturas/historial.png)
