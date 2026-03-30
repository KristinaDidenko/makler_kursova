import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Broker {
    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        while (true) {
            System.out.println("Меню:");
            System.out.println("1. Введення заявки на обмін");
            System.out.println("2. Пошук варіанту");
            System.out.println("3. Виведення картотеки");
            System.out.println("4. Вихід");
            System.out.print("Виберіть опцію: ");
            int choice = scanner.nextInt();
            scanner.nextLine();

            switch (choice) {
                case 1:
                    enterRequest();
                    break;
                case 2:
                    search();
                    break;
                case 3:
                    printCatalog();
                    break;
                case 4:
                    return;
                default:
                    System.out.println("Невірний вибір");
            }
        }
    }

    private static void enterRequest() {
        ExchangeRequest request = new ExchangeRequest();
        request.setDesired(readApartment("Введіть бажану квартиру:"));
        request.setAvailable(readApartment("Введіть наявну квартиру:"));
        JSONStorage.saveExchangeRequest(request);
        System.out.println("Заявка додана до картотеки та збережена у JSON");
    }

    private static Apartment readApartment(String prompt) {
        System.out.println(prompt);
        System.out.print("Кількість кімнат: ");
        int rooms = scanner.nextInt();
        System.out.print("Площа: ");
        double area = scanner.nextDouble();
        System.out.print("Поверх: ");
        int floor = scanner.nextInt();
        scanner.nextLine();
        System.out.print("Район: ");
        String district = scanner.nextLine();

        Apartment apartment = new Apartment();
        apartment.setRooms(rooms);
        apartment.setArea(area);
        apartment.setFloor(floor);
        apartment.setDistrict(district);
        return apartment;
    }

    private static void search() {
        ExchangeRequest candidate = new ExchangeRequest();
        candidate.setDesired(readApartment("Введіть бажану квартиру для пошуку:"));
        candidate.setAvailable(readApartment("Введіть наявну квартиру для пошуку:"));

        List<ExchangeRequest> catalog = new ArrayList<>(JSONStorage.loadRequests());
        ExchangeRequest match = ExchangeMatcher.findFirstMatch(catalog, candidate);

        if (match != null) {
            System.out.println("Знайдено відповідність:");
            System.out.println(match);
            catalog.removeIf(request -> request.getId() == match.getId());
            JSONStorage.saveRequests(catalog);
            System.out.println("Підібрана заявка вилучена з картотеки");
            return;
        }

        JSONStorage.saveExchangeRequest(candidate);
        System.out.println("Відповідність не знайдена, заявку додано до картотеки");
    }

    private static void printCatalog() {
        List<ExchangeRequest> catalog = JSONStorage.loadRequests();
        if (catalog.isEmpty()) {
            System.out.println("Картотека порожня");
            return;
        }

        for (ExchangeRequest request : catalog) {
            System.out.println("Заявка #" + request.getId());
            System.out.println(request);
            System.out.println("---");
        }
    }
}
