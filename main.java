import java.io.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;



// ----------------------- Data Models -----------------------
class Food implements Serializable {
    private static final long serialVersionUID = 1L;
    int itemNo;      // menu item id
    int quantity;    // units ordered
    double lineTotal; // price * quantity at time of order

    Food(int itemNo, int quantity, double lineTotal) {
        this.itemNo = itemNo;
        this.quantity = quantity;
        this.lineTotal = lineTotal;
    }
}

class Singleroom implements Serializable {
    private static final long serialVersionUID = 1L;
    String name;
    String contact;
    String gender;
    List<Food> food = new ArrayList<>();

    Singleroom(String name, String contact, String gender) {
        this.name = name;
        this.contact = contact;
        this.gender = gender;
    }
}

class Doubleroom extends Singleroom {
    private static final long serialVersionUID = 1L;
    String name2;
    String contact2;
    String gender2;

    Doubleroom(String name, String contact, String gender, String name2, String contact2, String gender2) {
        super(name, contact, gender);
        this.name2 = name2;
        this.contact2 = contact2;
        this.gender2 = gender2;
    }
}

enum RoomType { LUXURY_DOUBLE, DELUXE_DOUBLE, LUXURY_SINGLE, DELUXE_SINGLE }

class Booking implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    final int id;               // Booking ID
    final RoomType type;        // Room type bucket
    final int roomIndex;        // index within that type (0-based)
    final String primaryGuest;  // used on invoice
    final LocalDate checkIn;    // inclusive
    final LocalDate checkOut;   // exclusive

    Booking(RoomType type, int roomIndex, String primaryGuest, LocalDate checkIn, LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) throw new IllegalArgumentException("Check-out must be after check-in");
        this.id = SEQ.getAndIncrement();
        this.type = type;
        this.roomIndex = roomIndex;
        this.primaryGuest = primaryGuest;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
    }

    boolean overlaps(LocalDate in, LocalDate out) {
        // [checkIn, checkOut) overlaps [in, out)
        return !(out.isEqual(checkIn) || out.isBefore(checkIn) ||
                 in.isEqual(checkOut) || in.isAfter(checkOut));
    }

    public String toString() {
        return String.format("Booking #%d | %s[%d] | %s → %s | Guest: %s",
                id, type, roomIndex + 1, checkIn, checkOut, primaryGuest);
    }
}

class BookingService implements Serializable {
    private static final long serialVersionUID = 1L;
    private final Map<RoomType, Map<Integer, List<Booking>>> data = new EnumMap<>(RoomType.class);

    BookingService() {
        for (RoomType t : RoomType.values()) data.put(t, new HashMap<>());
    }

    List<Integer> findAvailable(RoomType type, int capacity, LocalDate in, LocalDate out) {
        List<Integer> free = new ArrayList<>();
        for (int idx = 0; idx < capacity; idx++) if (isFree(type, idx, in, out)) free.add(idx);
        return free; // 0-based indexes
    }

    boolean isFree(RoomType type, int idx, LocalDate in, LocalDate out) {
        List<Booking> list = data.get(type).getOrDefault(idx, Collections.emptyList());
        for (Booking b : list) if (b.overlaps(in, out)) return false;
        return true;
    }

    Booking book(RoomType type, int idx, String primaryGuest, LocalDate in, LocalDate out) {
        if (!isFree(type, idx, in, out)) throw new IllegalStateException("Room not free in that range");
        Booking b = new Booking(type, idx, primaryGuest, in, out);
        data.get(type).computeIfAbsent(idx, k -> new ArrayList<>()).add(b);
        return b;
    }

    boolean cancel(int bookingId) {
        for (var typeMap : data.values()) {
            for (var list : typeMap.values()) {
                Iterator<Booking> it = list.iterator();
                while (it.hasNext()) {
                    if (it.next().id == bookingId) { it.remove(); return true; }
                }
            }
        }
        return false;
    }

    List<Booking> listAll() {
        List<Booking> all = new ArrayList<>();
        for (var typeMap : data.values()) for (var list : typeMap.values()) all.addAll(list);
        all.sort(Comparator.comparing(b -> b.checkIn));
        return all;
    }
}

class HotelState implements Serializable {
    private static final long serialVersionUID = 1L;

    // Inventories
    Doubleroom[] luxuryDoubleRooms = new Doubleroom[10];
    Doubleroom[] deluxeDoubleRooms = new Doubleroom[20];
    Singleroom[] luxurySingleRooms = new Singleroom[10];
    Singleroom[] deluxeSingleRooms = new Singleroom[20];

    // Check-in/out dates for CURRENT occupancy (quick-book flow)
    LocalDate[] inLuxDbl = new LocalDate[10];
    LocalDate[] outLuxDbl = new LocalDate[10];
    LocalDate[] inDelDbl = new LocalDate[20];
    LocalDate[] outDelDbl = new LocalDate[20];
    LocalDate[] inLuxSgl = new LocalDate[10];
    LocalDate[] outLuxSgl = new LocalDate[10];
    LocalDate[] inDelSgl = new LocalDate[20];
    LocalDate[] outDelSgl = new LocalDate[20];

    // Date-based bookings (all future/past)
    BookingService bookingService = new BookingService();
}

// ----------------------- Main -----------------------
public class main {
    // Rates (per night)
    private static final double RATE_LUX_DB = 4000;
    private static final double RATE_DEL_DB = 3000;
    private static final double RATE_LUX_SG = 2200;
    private static final double RATE_DEL_SG = 1200;

    // Simple menu for room service (per item price)
    private static final Map<Integer, String> MENU_NAMES = new LinkedHashMap<>();
    private static final Map<Integer, Double> MENU_PRICES = new LinkedHashMap<>();
    static {
        MENU_NAMES.put(1, "Sandwich");     MENU_PRICES.put(1, 50.0);
        MENU_NAMES.put(2, "Pasta");        MENU_PRICES.put(2, 60.0);
        MENU_NAMES.put(3, "Noodles");      MENU_PRICES.put(3, 70.0);
        MENU_NAMES.put(4, "Coke");         MENU_PRICES.put(4, 30.0);
        MENU_NAMES.put(5, "Tea/Coffee");   MENU_PRICES.put(5, 25.0);
        MENU_NAMES.put(6, "Mineral Water");MENU_PRICES.put(6, 20.0);
    }

    static HotelState hotel = new HotelState();
    static Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        loadState();
        Runtime.getRuntime().addShutdownHook(new Thread(main::saveState));

        while (true) {
            try {
                System.out.println("\n===== HOTEL MANAGEMENT MENU =====");
                System.out.println("1. Display room details");
                System.out.println("2. Display room availability (today)");
                System.out.println("3. Quick book (check-in today)");
                System.out.println("4. Order food (for occupied room)");
                System.out.println("5. Checkout & bill");
                System.out.println("6. List all date-based bookings");
                System.out.println("7. Search rooms by date");
                System.out.println("8. Book by date (future)");
                System.out.println("9. Cancel a booking (by ID)");
                System.out.println("10. Exit");
                System.out.print("Enter choice: ");
                int choice = nextInt();

                switch (choice) {
                    case 1 -> displayRoomDetails();
                    case 2 -> displayAvailabilityToday();
                    case 3 -> quickBookToday();
                    case 4 -> orderFood();
                    case 5 -> checkout();
                    case 6 -> listBookings();
                    case 7 -> searchByDate();
                    case 8 -> bookByDate();
                    case 9 -> cancelBooking();
                    case 10 -> { saveState(); System.out.println("Goodbye!"); return; }
                    default -> System.out.println("Invalid choice.");
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
                sc.nextLine(); // clear bad input
            }
        }
    }

    // ----------------------- Old Logic (Integrated) -----------------------
    static void displayRoomDetails() {
        RoomType t = askRoomType();
        int cap = capacityOf(t);
        int idx = askRoomNumber1Based(cap) - 1;
        if (isDouble(t)) {
            Doubleroom room = getDoubleArray(t)[idx];
            if (room == null) { System.out.println("Room is empty."); return; }
            System.out.println("--- Guest Details ---");
            System.out.println("Primary: " + room.name + ", " + room.gender + ", " + room.contact);
            System.out.println("Secondary: " + room.name2 + ", " + room.gender2 + ", " + room.contact2);
           // printCurrentStayDates(t, idx);
            printFood(room.food);
        } else {
            Singleroom room = getSingleArray(t)[idx];
            if (room == null) { System.out.println("Room is empty."); return; }
            System.out.println("--- Guest Details ---");
            System.out.println("Name: " + room.name + ", " + room.gender + ", " + room.contact);
            //printCurrentStayDates(t, idx);
            printFood(room.food);
        }
    }

    static void displayAvailabilityToday() {
        LocalDate today = LocalDate.now();
        for (RoomType t : RoomType.values()) {
            int cap = capacityOf(t);
            List<Integer> freeNow = hotel.bookingService.findAvailable(t, cap, today, today.plusDays(1));
            // Also exclude rooms currently marked occupied via quick-book arrays
            List<Integer> occupiedNow = occupiedIndexesToday(t, today);
            freeNow.removeAll(occupiedNow);
            System.out.println(t + " free today (room numbers): " + to1BasedList(freeNow));
        }
    }

    static void quickBookToday() {
        RoomType t = askRoomType();
        int cap = capacityOf(t);
        LocalDate in = LocalDate.now();
        System.out.print("Nights to stay: ");
        int nights = Math.max(1, nextInt());
        LocalDate out = in.plusDays(nights);

        List<Integer> freeByDate = hotel.bookingService.findAvailable(t, cap, in, out);
        // remove rooms currently occupied via arrays
        freeByDate.removeAll(occupiedIndexesToday(t, in));
        if (freeByDate.isEmpty()) { System.out.println("No rooms available for those dates."); return; }
        System.out.println("Available rooms: " + to1BasedList(freeByDate));
        int idx = askRoomNumber1Based(cap) - 1;
        if (!freeByDate.contains(idx)) { System.out.println("Selected room not available."); return; }

        if (isDouble(t)) {
            System.out.print("Primary guest name: "); String n1 = nextWord();
            System.out.print("Primary contact: "); String c1 = nextWord();
            System.out.print("Primary gender: "); String g1 = nextWord();
            System.out.print("Secondary guest name: "); String n2 = nextWord();
            System.out.print("Secondary contact: "); String c2 = nextWord();
            System.out.print("Secondary gender: "); String g2 = nextWord();

            Doubleroom dr = new Doubleroom(n1, c1, g1, n2, c2, g2);
            getDoubleArray(t)[idx] = dr;
            setDates(t, idx, in, out);
            Booking b = hotel.bookingService.book(t, idx, n1, in, out);
            System.out.println("Booked! Booking ID: " + b.id);
        } else {
            System.out.print("Guest name: "); String n1 = nextWord();
            System.out.print("Contact: "); String c1 = nextWord();
            System.out.print("Gender: "); String g1 = nextWord();

            Singleroom sr = new Singleroom(n1, c1, g1);
            getSingleArray(t)[idx] = sr;
            setDates(t, idx, in, out);
            Booking b = hotel.bookingService.book(t, idx, n1, in, out);
            System.out.println("Booked! Booking ID: " + b.id);
        }
    }

    static void orderFood() {
        RoomType t = askRoomType();
        int cap = capacityOf(t);
        int idx = askRoomNumber1Based(cap) - 1;
        if (!isOccupied(t, idx)) { System.out.println("Room is empty."); return; }

        List<Food> foodList = isDouble(t) ? getDoubleArray(t)[idx].food : getSingleArray(t)[idx].food;

        while (true) {
            printMenu();
            System.out.print("Enter item number (0 to stop): ");
            int item = nextInt();
            if (item == 0) break;
            if (!MENU_PRICES.containsKey(item)) { System.out.println("Invalid item."); continue; }
            System.out.print("Quantity: ");
            int qty = Math.max(1, nextInt());
            double price = MENU_PRICES.get(item);
            foodList.add(new Food(item, qty, price * qty));
            System.out.println("Added: " + MENU_NAMES.get(item) + " x" + qty);
        }
    }
    static void checkout() {
        RoomType t = askRoomType();
        int cap = capacityOf(t);
        int idx = askRoomNumber1Based(cap) - 1;
        if (!isOccupied(t, idx)) { System.out.println("Room is already empty."); return; }

        LocalDate in = getInDate(t, idx);
        LocalDate out = getOutDate(t, idx);
        long nights = (in != null && out != null) ? ChronoUnit.DAYS.between(in, out) : 0;
        if (nights <= 0) {
            System.out.print("Nights stayed (not recorded): ");
            nights = Math.max(1, nextInt());
        }

        double roomRate = rateOf(t);
        double roomCharge = roomRate * nights;

        List<Food> foodList = isDouble(t) ? getDoubleArray(t)[idx].food : getSingleArray(t)[idx].food;
        double foodTotal = foodList.stream().mapToDouble(f -> f.lineTotal).sum();

        double subTotal = roomCharge + foodTotal;
        double tax = subTotal * 0.12; // 12% GST
        double grand = subTotal + tax;

        System.out.println("\n===== INVOICE =====");
        System.out.println("Room: " + t + " #" + (idx + 1));
        if (in != null && out != null) System.out.println("Stay: " + in + " → " + out + " (" + nights + " nights)");
        System.out.printf("Room charge: %.2f\n", roomCharge);
        System.out.printf("Food total: %.2f\n", foodTotal);
        System.out.printf("Subtotal : %.2f\n", subTotal);
        System.out.printf("GST 12%% : %.2f\n", tax);
        System.out.printf("TOTAL   : %.2f\n", grand);

        // Clear room
        if (isDouble(t)) getDoubleArray(t)[idx] = null; else getSingleArray(t)[idx] = null;
        setDates(t, idx, null, null);
        System.out.println("Checkout complete. Room is now available.");
    }

    // ----------------------- New Logic -----------------------
    static void listBookings() {
        var all = hotel.bookingService.listAll();
        if (all.isEmpty()) System.out.println("No bookings found."); else all.forEach(System.out::println);
    }

    static void searchByDate() {
        RoomType type = askRoomType();
        LocalDate in = askDate("Check-in");
        LocalDate out = askDate("Check-out");
        int cap = capacityOf(type);
        var free = hotel.bookingService.findAvailable(type, cap, in, out);
        // exclude rooms marked occupied by quick-book if overlapping today/these dates
        // (simple heuristic: if in <= today < out, remove current occupied indexes)
        LocalDate today = LocalDate.now();
        if (!(today.isBefore(in) || !today.isBefore(out))) {
            free.removeAll(occupiedIndexesToday(type, today));
        }
        System.out.println(free.isEmpty() ? "No rooms free." : "Free rooms: " + to1BasedList(free));
    }

    static void bookByDate() {
        RoomType type = askRoomType();
        int cap = capacityOf(type);
        LocalDate in = askDate("Check-in");
        LocalDate out = askDate("Check-out");
        var free = hotel.bookingService.findAvailable(type, cap, in, out);
        if (free.isEmpty()) { System.out.println("No rooms available."); return; }
        System.out.println("Available rooms: " + to1BasedList(free));
        int idx = askRoomNumber1Based(cap) - 1;
        if (!free.contains(idx)) { System.out.println("Selected room not available."); return; }

        System.out.print("Primary guest name: "); String guest = nextWord();
        Booking b = hotel.bookingService.book(type, idx, guest, in, out);
        System.out.println("Booked successfully! " + b);
    }

    static void cancelBooking() {
        System.out.print("Enter booking ID to cancel: ");
        int id = nextInt();
        boolean ok = hotel.bookingService.cancel(id);
        System.out.println(ok ? "Booking cancelled." : "Booking ID not found.");
    }

    // ----------------------- Helpers -----------------------
    static void printMenu() {
        System.out.println("\n--- Room Service Menu ---");
        for (var k : MENU_NAMES.keySet()) {
            System.out.printf("%d. %-16s Rs %.2f\n", k, MENU_NAMES.get(k), MENU_PRICES.get(k));
        }
    }

    static void printFood(List<Food> items) {
        if (items.isEmpty()) { System.out.println("No food orders yet."); return; }
        System.out.println("--- Food Orders ---");
        int i = 1;
        for (Food f : items) {
            String name = MENU_NAMES.getOrDefault(f.itemNo, "Item#" + f.itemNo);
            System.out.printf("%d) %s x%d  - Rs %.2f\n", i++, name, f.quantity, f.lineTotal);
        }
    }

    static RoomType askRoomType() {
        System.out.println("Choose Room Type: 1-LuxDbl  2-DelDbl  3-LuxSgl  4-DelSgl");
        int t = nextInt();
        return switch (t) {
            case 1 -> RoomType.LUXURY_DOUBLE;
            case 2 -> RoomType.DELUXE_DOUBLE;
            case 3 -> RoomType.LUXURY_SINGLE;
            case 4 -> RoomType.DELUXE_SINGLE;
            default -> { System.out.println("Invalid type."); yield askRoomType(); }
        };
    }

    static int askRoomNumber1Based(int capacity) {
        System.out.print("Enter room number (1-" + capacity + "): ");
        int num = nextInt();
        if (num < 1 || num > capacity) { System.out.println("Out of range."); return askRoomNumber1Based(capacity); }
        return num;
    }

    static LocalDate askDate(String label) {
        while (true) {
            System.out.print(label + " (yyyy-MM-dd): ");
            String s = sc.next();
            try { return LocalDate.parse(s); }
            catch (DateTimeParseException e) { System.out.println("Invalid date."); }
        }
    }

    static int nextInt() { while (!sc.hasNextInt()) { sc.next(); System.out.print("Enter a number: "); } return sc.nextInt(); }
    static String nextWord() { return sc.next(); }

    static double rateOf(RoomType t) {
        return switch (t) {
            case LUXURY_DOUBLE -> RATE_LUX_DB;
            case DELUXE_DOUBLE -> RATE_DEL_DB;
            case LUXURY_SINGLE -> RATE_LUX_SG;
            case DELUXE_SINGLE -> RATE_DEL_SG;
        };
    }

    static int capacityOf(RoomType t) {
        return switch (t) {
            case LUXURY_DOUBLE -> hotel.luxuryDoubleRooms.length;
            case DELUXE_DOUBLE -> hotel.deluxeDoubleRooms.length;
            case LUXURY_SINGLE -> hotel.luxurySingleRooms.length;
            case DELUXE_SINGLE -> hotel.deluxeSingleRooms.length;
        };
    }

    static boolean isDouble(RoomType t) { return t == RoomType.LUXURY_DOUBLE || t == RoomType.DELUXE_DOUBLE; }

    static Doubleroom[] getDoubleArray(RoomType t) {
        return (t == RoomType.LUXURY_DOUBLE) ? hotel.luxuryDoubleRooms : hotel.deluxeDoubleRooms;
    }
    static Singleroom[] getSingleArray(RoomType t) {
        return (t == RoomType.LUXURY_SINGLE) ? hotel.luxurySingleRooms : hotel.deluxeSingleRooms;
    }

    static void setDates(RoomType t, int idx, LocalDate in, LocalDate out) {
        switch (t) {
            case LUXURY_DOUBLE -> { hotel.inLuxDbl[idx] = in; hotel.outLuxDbl[idx] = out; }
            case DELUXE_DOUBLE -> { hotel.inDelDbl[idx] = in; hotel.outDelDbl[idx] = out; }
            case LUXURY_SINGLE -> { hotel.inLuxSgl[idx] = in; hotel.outLuxSgl[idx] = out; }
            case DELUXE_SINGLE -> { hotel.inDelSgl[idx] = in; hotel.outDelSgl[idx] = out; }
        }
    }

    static LocalDate getInDate(RoomType t, int idx) {
        return switch (t) {
            case LUXURY_DOUBLE -> hotel.inLuxDbl[idx];
            case DELUXE_DOUBLE -> hotel.inDelDbl[idx];
            case LUXURY_SINGLE -> hotel.inLuxSgl[idx];
            case DELUXE_SINGLE -> hotel.inDelSgl[idx];
        };
    }
    static LocalDate getOutDate(RoomType t, int idx) {
        return switch (t) {
            case LUXURY_DOUBLE -> hotel.outLuxDbl[idx];
            case DELUXE_DOUBLE -> hotel.outDelDbl[idx];
            case LUXURY_SINGLE -> hotel.outLuxSgl[idx];
            case DELUXE_SINGLE -> hotel.outDelSgl[idx];
        };
    }

    static boolean isOccupied(RoomType t, int idx) {
        if (isDouble(t)) return getDoubleArray(t)[idx] != null; else return getSingleArray(t)[idx] != null;
    }

    static List<Integer> occupiedIndexesToday(RoomType t, LocalDate today) {
        List<Integer> occ = new ArrayList<>();
        int cap = capacityOf(t);
        for (int i = 0; i < cap; i++) {
            LocalDate in = getInDate(t, i), out = getOutDate(t, i);
            if (in != null && out != null && !today.isBefore(in) && today.isBefore(out)) occ.add(i);
        }
        return occ;
    }

    static List<Integer> to1BasedList(List<Integer> zeroBased) {
        List<Integer> res = new ArrayList<>();
        for (int i : zeroBased) res.add(i + 1);
        return res;
    }

    // ----------------------- Persistence -----------------------
    static void loadState() {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream("backup"))) {
            hotel = (HotelState) ois.readObject();
            System.out.println("[State loaded]");
        } catch (Exception ignored) { System.out.println("[Starting fresh]"); }
    }

    static void saveState() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream("backup"))) {
            oos.writeObject(hotel);
            System.out.println("[State saved]");
        } catch (Exception e) {
            System.out.println("Error saving state: " + e);
        }
    }
}
