# Hotel app: plain Java, MVC only (no Spring Boot). Patterns: State, Factory Method, Observer, Facade

Reservations, room-service orders and an admin dashboard.
Java 17 + PostgreSQL + HTML/CSS/JS. One library only: the PostgreSQL JDBC driver.

## Run it (VS Code)

1. In pgAdmin create a database named **hotel_plain_db** (a new one, do not reuse `hotel_db`).
2. Open `src/main/resources/app.properties` and put your PostgreSQL password in `db.password`.
3. Open the folder in VS Code (Extension Pack for Java). Wait for "Java: Ready".
4. Open `src/main/java/com/hotel/Main.java` and click **Run** above `main`.
5. Open http://localhost:8080

Tables and demo data are created automatically on the first run.
Demo logins: `admin@hotel.com / admin123` and `guest@hotel.com / guest123`.

## What changed in this version

| Weak point before | Fix now |
| --- | --- |
| Every query opened a new database connection | `ConnectionPool`: 10 connections opened once and lent out. No library, change the size with `db.pool.size` |
| No transaction when saving an order and its lines, or when booking | `Db.inTransaction(...)`: all statements succeed together or are all cancelled (ROLLBACK) |
| Two guests booking the same room at the same time could both succeed | The booking locks the room row (`SELECT ... FOR UPDATE`) and checks availability inside the same transaction, so the second guest waits, then gets "already booked" |
| Sessions in memory, lost when the server restarts | Table `sessions` in PostgreSQL (only a SHA-256 hash of the token is stored), 7 days, expired ones deleted every hour |
| Admin search loaded everything and filtered in Java | The filtering is done by PostgreSQL (SQL `WHERE`), and room availability is one single query |

Also: max stay of 30 nights, status changes lock the row (two admins cannot change the same reservation at once),
order lines are loaded with one query, indexes on the booking tables, and a clean shutdown (Ctrl+C closes the pool).
Existing databases are upgraded automatically (the new tables are created at startup, your data stays).

## MVC, and nothing else

| Part | Folder | Job |
| --- | --- | --- |
| **Model** | `model/` | data, the hotel rules AND the SQL (each class loads and saves itself) |
| **View** | `src/main/resources/public/` | HTML, CSS and JS: draws the pages in the browser |
| **Controller** | `controller/` | receives a request, calls the model, answers with JSON |

`browser (View) -> Router -> Controller -> Model -> PostgreSQL`, and the JSON answer goes back up.
No `repository/` or `service/` folder. Design patterns used: State, Factory Method, Observer, Facade.

## Inheritance instead of enums

The kind of a room, the role of a user and the category of a dish are **parent and child classes**, not enums:

| Parent (abstract) | Children | What each child decides |
| --- | --- | --- |
| `Room` | `SingleRoom`, `DoubleRoom`, `FamilyRoom`, `SuiteRoom` | its `getType()` text and `maxCapacity()` (2, 3, 8, 6 guests) |
| `User` | `Guest`, `Admin` | its `getRole()` text and `isAdmin()` |
| `MenuItem` | `BreakfastItem`, `MainDish`, `DrinkItem`, `DessertItem` | its `getCategory()` text |

The database still stores the same text (`SINGLE`, `GUEST`, `BREAKFAST`...), so existing data keeps working and the
browser receives the same JSON. When a row is loaded, the Factory Method creators (`RoomCreator`, `UserCreator`, `MenuItemCreator`)
create the right child class. Creating a user goes through the child: `Guest.register(...)`, `Admin.register(...)`.
The two `Status` enums stay as they are: they belong to the State pattern.

## Design patterns

### Used today

| Pattern | Where | What it does |
| --- | --- | --- |
| **State** | `model/state/` and `model/state/order/` | each status of a reservation or an order is an object that knows its own rules (next statuses, cancellable, orderable) |
| **Factory Method** | `UserCreator`, `RoomCreator`, `MenuItemCreator` and their concrete creators (`GuestCreator`, `SingleRoomCreator`, `BreakfastCreator`...), in `model/` | each abstract creator declares the factory method (`createUser()`, `createRoom()`, `createMenuItem()`) and each concrete creator overrides it to build one child class. `forRole(...)`, `forType(...)` and `forCategory(...)` pick the right creator from the text stored in the database. No other class writes `new Guest()` or `new SingleRoom()`. To add a new kind: one product class, one creator class and one `case` line. |
| **Observer** | `model/observer/` | `Room` is the publisher: it holds an `EventManager` (`subscribe`, `unsubscribe`, `notify`). A guest who wants an occupied room presses *Notify me when this room is free*, which subscribes a `GuestNotifier` (a `RoomListener`) to that room. When a reservation is cancelled or checked out, `Reservation` calls `room.free()`; if nobody else holds the room tonight, the manager calls `update(roomNumber)` on every waiting listener, and `GuestNotifier` saves a `Notification` (bell in the menu bar). Each guest is told once. Waiting guests are kept in memory, so they are forgotten when the server restarts. |
| **Facade** | `facade/DashboardFacade.java` | one call, `DashboardFacade.stats()`, gathers the admin dashboard numbers from `Room`, `Reservation`, `User` and `FoodOrder`. `AdminController` only calls the facade and does not know these four classes. It is used here because one screen needs several classes; the other controllers call a single model class, so they do not need a facade. |

### Ready for the next patterns

| Later pattern | Feature | Where it plugs in today |
| --- | --- | --- |
| Builder | creating a booking or an order | `BookingRequest` and `OrderRequest`: the builder would build one of these, then call `Reservation.book(request)` or `FoodOrder.place(request)`. |
| Strategy | offers | `Reservation.totalFor(room, request)`: the only place that computes a price. It receives the user, the dates and the room, which is all an offer rule needs. |
| Decorator | extras (breakfast, late check-out...) | the `Billable` interface: an extra would wrap a `Billable` and add to its `getTotalPrice()`. |
| Composite | invoice | `Billable` plus `FoodOrder.findByReservation(id)`: an invoice groups a reservation and its orders, all seen as `Billable`. |

OOP concepts used on purpose: **inheritance** (`Entity`, `Room`, `User`, `MenuItem` and their children),
**abstraction** (abstract classes and the `Billable` / state interfaces), **polymorphism** (a list of `Billable`,
the state objects), **encapsulation** (private fields, immutable request records, the model package owns the `id`).

## Files

```
pom.xml                      the PostgreSQL driver dependency
src/main/java/com/hotel/
  Main.java                  starts pool, database, routes, web server, session cleaner
  AppException.java          an error with an HTTP status and a message for the user
  model/
    ConnectionPool.java      lends database connections
    Db.java                  runs SQL through JDBC: query, insert, update, inTransaction
    Session.java             login sessions stored in PostgreSQL
    Entity.java              parent of every class stored in a table (it holds the id)
    UserCreator.java, RoomCreator.java, MenuItemCreator.java   FACTORY METHOD: abstract creators (factory method + forRole / forType / forCategory)
    GuestCreator.java, AdminCreator.java, SingleRoomCreator.java, DoubleRoomCreator.java, FamilyRoomCreator.java,
    SuiteRoomCreator.java, BreakfastCreator.java, MainCreator.java, DrinkCreator.java, DessertCreator.java   the concrete creators
    Notification.java        a message for a guest (stored in the notifications table)
    Billable.java            interface: anything with a price that can appear on a bill
    BookingRequest.java      one immutable object with everything needed to book a room
    OrderRequest.java        one immutable object with everything needed to place an order
    User.java                parent class of Guest and Admin: login, sign up, salted PBKDF2 password hash
    Guest.java, Admin.java   the two kinds of user (extend User)
    Room.java                parent class of the room kinds: availability (date overlap), room row lock
    SingleRoom.java, DoubleRoom.java, FamilyRoom.java, SuiteRoom.java   the room kinds (extend Room)
    Reservation.java         booking (transaction + lock), cancel, status rules, search
    MenuItem.java            parent class of the dish categories: room-service menu
    BreakfastItem.java, MainDish.java, DrinkItem.java, DessertItem.java   the categories (extend MenuItem)
    FoodOrder.java           order (transaction), cancel, status changes (+ nested Item)
    Seed.java                creates tables + demo data on first run (in one transaction)
    observer/                OBSERVER pattern
      EventManager.java        keeps the listeners per room: subscribe / unsubscribe / notify
      RoomListener.java        interface: update(roomNumber)
      GuestNotifier.java       listener: saves a Notification for the guest when the room is free
  facade/
    DashboardFacade.java     FACADE: one call that gathers the dashboard numbers from four model classes
  controller/
    Router.java              maps "GET /api/rooms/{id}" to the right method
    Ctx.java                 one request: inputs, logged-in user, session cookie, answer
    Json.java                Java object -> JSON text
    StaticFiles.java         serves the View files
    Auth/Room/Reservation/Order/Admin/NotificationController.java
src/main/resources/
  app.properties             port, database, pool size, hotel name, currency
  schema.sql                 the 8 tables + indexes
  public/index.html, css/style.css, js/api.js, js/app.js   the View
```

## Endpoints

| Who | Endpoint |
| --- | --- |
| Public | `GET /api/config`, `GET /api/rooms[?checkIn&checkOut]`, `GET /api/rooms/{id}`, `GET /api/menu`, `POST /api/register`, `POST /api/login`, `POST /api/logout`, `GET /api/me` |
| Guest | `POST /api/reservations`, `GET /api/my/reservations`, `POST /api/my/reservations/{id}/cancel`, `POST /api/orders`, `GET /api/my/orders`, `POST /api/my/orders/{id}/cancel`, `GET /api/my/notifications`, `GET /api/my/notifications/unread`, `POST /api/my/notifications/read` |
| Admin | `GET /api/admin/dashboard`, `GET /api/admin/reservations[?q&status]`, `POST /api/admin/reservations/{id}/status`, `GET /api/admin/orders`, `POST /api/admin/orders/{id}/status`, `GET /api/admin/rooms`, `POST /api/admin/rooms`, `POST /api/admin/rooms/{id}/toggle`, `POST /api/admin/menu/{id}/toggle` |

## Good to know

- Booking flow: lock room -> check dates -> insert, all in one transaction. The "already booked" answer (409) is guaranteed even with simultaneous clicks.
- Placing an order inserts the order and all its lines in one transaction: nothing is saved if one line is wrong.
- Passwords are salted PBKDF2 hashes. The cookie is `HttpOnly` + `SameSite=Lax`. If you publish the site with HTTPS, add `Secure` to the cookie in `Ctx.login`.
- Tested on PostgreSQL: 12 simultaneous bookings of one room gave exactly 1 success and 11 "already booked"; sessions survive a server restart; a failed order leaves nothing behind.
