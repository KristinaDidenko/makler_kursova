import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class ProjectSelfTest {
    private static int assertions = 0;

    public static void main(String[] args) throws Exception {
        Path tempDataDir = Files.createTempDirectory("makler-self-test");
        System.setProperty("makler.dataDir", tempDataDir.toString());

        resetStorage();
        testMatchingAlgorithm();
        resetStorage();
        testJsonPersistence();
        resetStorage();
        testRestSearchAndCompletion();

        System.out.println("Усі тести пройдено успішно. Перевірок виконано: " + assertions);
        System.out.println("Тимчасові дані тестів: " + tempDataDir);
    }

    private static void testMatchingAlgorithm() {
        Apartment desired = apartment(0, 2, 50.0, 3, "Центр");
        Apartment offeredWithinTolerance = apartment(0, 2, 54.0, 3, "Сихів");
        Apartment offeredOutsideTolerance = apartment(0, 2, 58.0, 3, "Сихів");
        Apartment offeredWrongFloor = apartment(0, 2, 50.0, 5, "Сихів");

        assertTrue(ExchangeMatcher.matches(desired, offeredWithinTolerance),
            "Збіг має спрацьовувати для однакових кімнат, поверху і площі в межах 10%");
        assertTrue(!ExchangeMatcher.matches(desired, offeredOutsideTolerance),
            "Збіг не має спрацьовувати, якщо різниця площі перевищує 10%");
        assertTrue(!ExchangeMatcher.matches(desired, offeredWrongFloor),
            "Збіг не має спрацьовувати для іншого поверху");
    }

    private static void testJsonPersistence() {
        Apartment apartment = JSONStorage.saveApartment(apartment(0, 1, 32.5, 2, "Шевченківський"));

        ExchangeRequest request = new ExchangeRequest();
        request.setDesired(apartment(0, 2, 55.0, 4, "Личаківський"));
        request.setAvailable(apartment(0, 1, 32.5, 2, "Шевченківський"));
        JSONStorage.saveExchangeRequest(request);

        assertEquals(1, apartment.getId(), "Перша квартира має отримати ID 1");
        assertEquals(1, JSONStorage.loadApartments().size(), "Квартира має зберігатися у JSON");
        assertEquals(1, JSONStorage.loadRequests().size(), "Заявка має зберігатися у JSON");
        assertEquals(2, JSONStorage.nextApartmentId(), "Наступний ID квартири має обчислюватися зі сховища");
        assertEquals(2, JSONStorage.nextRequestId(), "Наступний ID заявки має обчислюватися зі сховища");
    }

    private static void testRestSearchAndCompletion() throws Exception {
        Apartment listedApartmentA = JSONStorage.saveApartment(apartment(0, 2, 50.0, 3, "Центр"));
        Apartment listedApartmentB = JSONStorage.saveApartment(apartment(0, 3, 70.0, 5, "Сихів"));

        HttpServer server = ApiServer.createServer(0);
        server.start();

        int port = server.getAddress().getPort();
        HttpClient client = HttpClient.newHttpClient();

        try {
            JSONObject firstRequestPayload = new JSONObject()
                .put("desired", apartmentJson(listedApartmentB.getId(), 3, 70.0, 5, "Сихів"))
                .put("available", apartmentJson(0, 2, 50.0, 3, "Центр"));

            JSONObject secondRequestPayload = new JSONObject()
                .put("desired", apartmentJson(listedApartmentA.getId(), 2, 50.0, 3, "Центр"))
                .put("available", apartmentJson(0, 3, 68.0, 5, "Сихів"));

            JSONObject createdFirst = postJson(client, port, "/api/requests", firstRequestPayload);
            JSONObject createdSecond = postJson(client, port, "/api/requests", secondRequestPayload);

            int firstRequestId = createdFirst.getJSONObject("request").getInt("id");
            int secondRequestId = createdSecond.getJSONObject("request").getInt("id");

            JSONArray requests = getJsonArray(client, port, "/api/requests");
            assertEquals(2, requests.length(), "REST API має повертати обидві створені заявки");

            JSONObject firstRequestFromApi = findById(requests, firstRequestId);
            JSONObject secondRequestFromApi = findById(requests, secondRequestId);
            assertEquals(1, firstRequestFromApi.getInt("matchesCount"), "Перша заявка має мати один збіг");
            assertEquals(1, secondRequestFromApi.getInt("matchesCount"), "Друга заявка має мати один збіг");

            JSONArray matches = getJsonArray(client, port, "/api/requests/" + firstRequestId + "/matches");
            assertEquals(1, matches.length(), "Пошук відповідностей має знаходити сумісну заявку");
            assertEquals(secondRequestId, matches.getJSONObject(0).getInt("id"), "Має повертатися ID сумісної заявки");

            JSONObject completionResponse = postJson(client, port,
                "/api/requests/" + firstRequestId + "/matches/" + secondRequestId + "/complete",
                new JSONObject());
            assertTrue(completionResponse.getBoolean("success"), "Завершення обміну через REST має бути успішним");
            assertEquals(0, JSONStorage.loadRequests().size(), "Після завершення обміну обидві заявки мають бути видалені");
            assertEquals(0, JSONStorage.loadApartments().size(), "Квартири, що брали участь в обміні, мають бути прибрані з каталогу");
        } finally {
            server.stop(0);
        }
    }

    private static JSONObject postJson(HttpClient client, int port, String path, JSONObject body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IllegalStateException("POST " + path + " завершився з кодом " + response.statusCode() + ": " + response.body());
        }
        return new JSONObject(response.body());
    }

    private static JSONArray getJsonArray(HttpClient client, int port, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + path))
            .GET()
            .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IllegalStateException("GET " + path + " завершився з кодом " + response.statusCode() + ": " + response.body());
        }
        return new JSONArray(response.body());
    }

    private static JSONObject findById(JSONArray array, int id) {
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            if (item.getInt("id") == id) {
                return item;
            }
        }
        throw new IllegalStateException("Елемент з ID " + id + " не знайдено у відповіді");
    }

    private static JSONObject apartmentJson(int id, int rooms, double area, int floor, String district) {
        JSONObject apartment = new JSONObject();
        if (id > 0) {
            apartment.put("id", id);
        }
        apartment.put("rooms", rooms);
        apartment.put("area", area);
        apartment.put("floor", floor);
        apartment.put("district", district);
        apartment.put("description", "");
        apartment.put("photos", new JSONArray());
        return apartment;
    }

    private static Apartment apartment(int id, int rooms, double area, int floor, String district) {
        Apartment apartment = new Apartment();
        apartment.setId(id);
        apartment.setRooms(rooms);
        apartment.setArea(area);
        apartment.setFloor(floor);
        apartment.setDistrict(district);
        apartment.setDescription("");
        apartment.setPhotos(new ArrayList<>());
        return apartment;
    }

    private static void resetStorage() {
        JSONStorage.saveApartments(new ArrayList<>());
        JSONStorage.saveRequests(new ArrayList<>());
    }

    private static void assertTrue(boolean condition, String message) {
        assertions++;
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private static void assertEquals(int expected, int actual, String message) {
        assertions++;
        if (expected != actual) {
            throw new IllegalStateException(message + " Очікувалось: " + expected + ", отримано: " + actual);
        }
    }
}
