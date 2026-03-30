import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class ApiServer {
    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getProperty("makler.port", String.valueOf(DEFAULT_PORT)));
        HttpServer server = createServer(port);
        server.start();
        System.out.println("Server запущений на http://localhost:" + server.getAddress().getPort());
    }

    public static HttpServer createServer(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/apartments", new ApartmentsHandler());
        server.createContext("/api/apartments/", new ApartmentDetailHandler());
        server.createContext("/api/requests", new RequestsHandler());
        server.createContext("/api/requests/", new RequestDetailHandler());
        server.createContext("/", new StaticFileHandler());
        server.setExecutor(null);
        return server;
    }

    static class ApartmentsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();

            if (method.equals("GET")) {
                List<Apartment> apartments = JSONStorage.loadApartments();
                JSONArray arr = new JSONArray();
                for (Apartment apt : apartments) {
                    arr.put(apartmentToJSON(apt));
                }
                sendJson(exchange, 200, arr);
            } else if (method.equals("POST")) {
                Apartment apartment = jsonToApartment(new JSONObject(readBody(exchange)));
                Apartment savedApartment = JSONStorage.saveApartment(apartment);

                JSONObject response = new JSONObject();
                response.put("success", true);
                response.put("apartment", apartmentToJSON(savedApartment));
                sendJson(exchange, 201, response);
            } else {
                sendMethodNotAllowed(exchange);
            }
        }
    }

    static class ApartmentDetailHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            Integer apartmentId = parseIdFromPath(exchange.getRequestURI().getPath(), "/api/apartments/");
            if (apartmentId == null) {
                sendError(exchange, 400, "Некоректний ідентифікатор квартири");
                return;
            }

            String method = exchange.getRequestMethod();
            List<Apartment> apartments = JSONStorage.loadApartments();
            Apartment apartment = findApartmentById(apartments, apartmentId);

            if (method.equals("GET")) {
                if (apartment == null) {
                    sendError(exchange, 404, "Квартиру не знайдено");
                    return;
                }
                sendJson(exchange, 200, apartmentToJSON(apartment));
                return;
            }

            if (method.equals("PUT")) {
                if (apartment == null) {
                    sendError(exchange, 404, "Квартиру не знайдено");
                    return;
                }

                JSONObject payload = new JSONObject(readBody(exchange));
                if (payload.has("rooms")) apartment.setRooms(payload.getInt("rooms"));
                if (payload.has("area")) apartment.setArea(payload.getDouble("area"));
                if (payload.has("floor")) apartment.setFloor(payload.getInt("floor"));
                if (payload.has("district")) apartment.setDistrict(payload.getString("district"));
                if (payload.has("description")) apartment.setDescription(payload.getString("description"));
                if (payload.has("photos")) apartment.setPhotos(jsonArrayToList(payload.getJSONArray("photos")));

                JSONStorage.updateApartment(apartmentId, apartment);

                JSONObject response = new JSONObject();
                response.put("success", true);
                response.put("apartment", apartmentToJSON(apartment));
                sendJson(exchange, 200, response);
                return;
            }

            if (method.equals("DELETE")) {
                JSONStorage.deleteApartment(apartmentId);
                sendJson(exchange, 200, new JSONObject().put("success", true));
                return;
            }

            sendMethodNotAllowed(exchange);
        }
    }

    static class RequestsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();

            if (method.equals("GET")) {
                List<ExchangeRequest> requests = JSONStorage.loadRequests();
                JSONArray arr = new JSONArray();
                for (ExchangeRequest request : requests) {
                    arr.put(requestToJSON(request, countMatches(requests, request)));
                }
                sendJson(exchange, 200, arr);
            } else if (method.equals("POST")) {
                ExchangeRequest request = jsonToRequest(new JSONObject(readBody(exchange)));
                ExchangeRequest savedRequest = JSONStorage.saveExchangeRequest(request);
                List<ExchangeRequest> requests = JSONStorage.loadRequests();

                JSONObject response = new JSONObject();
                response.put("success", true);
                response.put("request", requestToJSON(savedRequest, countMatches(requests, savedRequest)));
                sendJson(exchange, 201, response);
            } else {
                sendMethodNotAllowed(exchange);
            }
        }
    }

    static class RequestDetailHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String suffix = exchange.getRequestURI().getPath().substring("/api/requests/".length());
            String[] parts = suffix.split("/");

            if (parts.length == 0 || parts[0].isBlank()) {
                sendError(exchange, 400, "Некоректний шлях запиту");
                return;
            }

            Integer requestId = parseId(parts[0]);
            if (requestId == null) {
                sendError(exchange, 400, "Некоректний ідентифікатор заявки");
                return;
            }

            String method = exchange.getRequestMethod();

            if (parts.length == 1) {
                if (method.equals("GET")) {
                    handleGetRequest(exchange, requestId);
                } else if (method.equals("DELETE")) {
                    JSONStorage.deleteExchangeRequest(requestId);
                    sendJson(exchange, 200, new JSONObject().put("success", true));
                } else {
                    sendMethodNotAllowed(exchange);
                }
                return;
            }

            if (parts.length == 2 && "matches".equals(parts[1])) {
                if (!method.equals("GET")) {
                    sendMethodNotAllowed(exchange);
                    return;
                }
                handleGetMatches(exchange, requestId);
                return;
            }

            if (parts.length == 4 && "matches".equals(parts[1]) && "complete".equals(parts[3])) {
                if (!method.equals("POST")) {
                    sendMethodNotAllowed(exchange);
                    return;
                }

                Integer matchedRequestId = parseId(parts[2]);
                if (matchedRequestId == null) {
                    sendError(exchange, 400, "Некоректний ідентифікатор підібраної заявки");
                    return;
                }

                handleCompleteMatch(exchange, requestId, matchedRequestId);
                return;
            }

            sendError(exchange, 404, "Маршрут не знайдено");
        }

        private void handleGetRequest(HttpExchange exchange, int requestId) throws IOException {
            List<ExchangeRequest> requests = JSONStorage.loadRequests();
            ExchangeRequest request = findRequestById(requests, requestId);
            if (request == null) {
                sendError(exchange, 404, "Заявку не знайдено");
                return;
            }

            sendJson(exchange, 200, requestToJSON(request, countMatches(requests, request)));
        }

        private void handleGetMatches(HttpExchange exchange, int requestId) throws IOException {
            List<ExchangeRequest> requests = JSONStorage.loadRequests();
            ExchangeRequest request = findRequestById(requests, requestId);
            if (request == null) {
                sendError(exchange, 404, "Заявку не знайдено");
                return;
            }

            JSONArray matches = new JSONArray();
            for (ExchangeRequest match : ExchangeMatcher.findMatches(requests, request)) {
                matches.put(requestToJSON(match, countMatches(requests, match)));
            }
            sendJson(exchange, 200, matches);
        }

        private void handleCompleteMatch(HttpExchange exchange, int requestId, int matchedRequestId) throws IOException {
            List<ExchangeRequest> requests = JSONStorage.loadRequests();
            ExchangeRequest request = findRequestById(requests, requestId);
            ExchangeRequest matchedRequest = findRequestById(requests, matchedRequestId);

            if (request == null || matchedRequest == null) {
                sendError(exchange, 404, "Одну із заявок не знайдено");
                return;
            }

            if (!ExchangeMatcher.requestsMatch(request, matchedRequest)) {
                sendError(exchange, 400, "Заявки не відповідають умовам обміну");
                return;
            }

            requests.removeIf(current -> current.getId() == requestId || current.getId() == matchedRequestId);
            JSONStorage.saveRequests(requests);

            List<Apartment> apartments = JSONStorage.loadApartments();
            apartments.removeIf(apartment ->
                apartment.getId() == request.getDesired().getId()
                    || apartment.getId() == matchedRequest.getDesired().getId()
            );
            JSONStorage.saveApartments(apartments);

            JSONObject response = new JSONObject();
            response.put("success", true);
            response.put("message", "Обмін між заявками успішно завершено");
            response.put("completedRequestIds", new JSONArray().put(requestId).put(matchedRequestId));
            sendJson(exchange, 200, response);
        }
    }

    static class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String rawPath = exchange.getRequestURI().getPath();
            String path = rawPath.equals("/") ? "/index.html" : rawPath;

            Path publicDir = Paths.get("public").toAbsolutePath().normalize();
            Path requestedFile = publicDir.resolve(path.substring(1)).normalize();

            if (!requestedFile.startsWith(publicDir) || !Files.exists(requestedFile)) {
                sendText(exchange, 404, "text/plain; charset=UTF-8", "Not found");
                return;
            }

            byte[] content = Files.readAllBytes(requestedFile);
            String contentType = getContentType(requestedFile.getFileName().toString());
            sendBytes(exchange, 200, contentType, content);
        }

        private String getContentType(String path) {
            if (path.endsWith(".html")) return "text/html; charset=UTF-8";
            if (path.endsWith(".css")) return "text/css; charset=UTF-8";
            if (path.endsWith(".js")) return "application/javascript; charset=UTF-8";
            if (path.endsWith(".json")) return "application/json; charset=UTF-8";
            return "text/plain; charset=UTF-8";
        }
    }

    private static void sendJson(HttpExchange exchange, int code, Object response) throws IOException {
        sendBytes(exchange, code, "application/json; charset=UTF-8", response.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void sendText(HttpExchange exchange, int code, String contentType, String response) throws IOException {
        sendBytes(exchange, code, contentType, response.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendBytes(HttpExchange exchange, int code, String contentType, byte[] response) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(code, response.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }

    private static void sendMethodNotAllowed(HttpExchange exchange) throws IOException {
        sendError(exchange, 405, "Метод не підтримується");
    }

    private static void sendError(HttpExchange exchange, int code, String message) throws IOException {
        JSONObject error = new JSONObject();
        error.put("success", false);
        error.put("error", message);
        sendJson(exchange, code, error);
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    private static JSONObject apartmentToJSON(Apartment apt) {
        JSONObject obj = new JSONObject();
        obj.put("id", apt.getId());
        obj.put("rooms", apt.getRooms());
        obj.put("area", apt.getArea());
        obj.put("floor", apt.getFloor());
        obj.put("district", apt.getDistrict());
        obj.put("description", apt.getDescription() != null ? apt.getDescription() : "");
        obj.put("photos", new JSONArray(apt.getPhotos()));
        obj.put("createdAt", apt.getCreatedAt());
        return obj;
    }

    private static JSONObject requestToJSON(ExchangeRequest request, int matchesCount) {
        JSONObject obj = new JSONObject();
        obj.put("id", request.getId());
        obj.put("desired", apartmentToJSON(request.getDesired()));
        obj.put("available", apartmentToJSON(request.getAvailable()));
        obj.put("createdAt", request.getCreatedAt());
        obj.put("matchesCount", matchesCount);
        return obj;
    }

    private static Apartment jsonToApartment(JSONObject obj) {
        Apartment apartment = new Apartment();
        if (obj.has("id")) apartment.setId(obj.getInt("id"));
        apartment.setRooms(obj.getInt("rooms"));
        apartment.setArea(obj.getDouble("area"));
        apartment.setFloor(obj.getInt("floor"));
        apartment.setDistrict(obj.optString("district", ""));
        apartment.setDescription(obj.optString("description", ""));
        if (obj.has("createdAt")) {
            apartment.setCreatedAt(obj.getLong("createdAt"));
        }
        if (obj.has("photos")) {
            apartment.setPhotos(jsonArrayToList(obj.getJSONArray("photos")));
        }
        return apartment;
    }

    private static ExchangeRequest jsonToRequest(JSONObject obj) {
        ExchangeRequest request = new ExchangeRequest();
        request.setDesired(jsonToApartment(obj.getJSONObject("desired")));
        request.setAvailable(jsonToApartment(obj.getJSONObject("available")));
        if (obj.has("createdAt")) {
            request.setCreatedAt(obj.getLong("createdAt"));
        }
        return request;
    }

    private static List<String> jsonArrayToList(JSONArray array) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            values.add(array.getString(i));
        }
        return values;
    }

    private static int countMatches(List<ExchangeRequest> requests, ExchangeRequest current) {
        return ExchangeMatcher.findMatches(requests, current).size();
    }

    private static Apartment findApartmentById(List<Apartment> apartments, int apartmentId) {
        for (Apartment apartment : apartments) {
            if (apartment.getId() == apartmentId) {
                return apartment;
            }
        }
        return null;
    }

    private static ExchangeRequest findRequestById(List<ExchangeRequest> requests, int requestId) {
        for (ExchangeRequest request : requests) {
            if (request.getId() == requestId) {
                return request;
            }
        }
        return null;
    }

    private static Integer parseIdFromPath(String path, String prefix) {
        if (!path.startsWith(prefix)) {
            return null;
        }
        return parseId(path.substring(prefix.length()));
    }

    private static Integer parseId(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
