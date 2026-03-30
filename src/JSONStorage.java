import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class JSONStorage {
    private static final Path DATA_DIR = Paths.get(System.getProperty("makler.dataDir", "data"));
    private static final Path APARTMENTS_FILE = DATA_DIR.resolve("apartments.json");
    private static final Path REQUESTS_FILE = DATA_DIR.resolve("requests.json");

    static {
        ensureStorage();
    }

    public static synchronized Apartment saveApartment(Apartment apt) {
        try {
            JSONArray apartments = loadApartmentsJSON();
            if (apt.getId() <= 0) {
                apt.setId(nextApartmentId());
            }
            apartments.put(apartmentToJSON(apt));
            writeJsonArray(APARTMENTS_FILE, apartments);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return apt;
    }

    public static synchronized List<Apartment> loadApartments() {
        List<Apartment> apartments = new ArrayList<>();
        try {
            JSONArray array = loadApartmentsJSON();
            for (int i = 0; i < array.length(); i++) {
                apartments.add(jsonToApartment(array.getJSONObject(i)));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return apartments;
    }

    public static synchronized void saveApartments(List<Apartment> apartments) {
        JSONArray array = new JSONArray();
        for (Apartment apartment : apartments) {
            array.put(apartmentToJSON(apartment));
        }

        try {
            writeJsonArray(APARTMENTS_FILE, array);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static synchronized void updateApartment(int id, Apartment apt) {
        List<Apartment> apartments = loadApartments();
        for (int i = 0; i < apartments.size(); i++) {
            if (apartments.get(i).getId() == id) {
                apt.setId(id);
                apartments.set(i, apt);
                break;
            }
        }
        saveApartments(apartments);
    }

    public static synchronized void deleteApartment(int id) {
        List<Apartment> apartments = loadApartments();
        apartments.removeIf(apartment -> apartment.getId() == id);
        saveApartments(apartments);
    }

    public static synchronized int nextApartmentId() {
        int maxId = 0;
        for (Apartment apartment : loadApartments()) {
            maxId = Math.max(maxId, apartment.getId());
        }
        return maxId + 1;
    }

    public static synchronized ExchangeRequest saveExchangeRequest(ExchangeRequest req) {
        try {
            JSONArray requests = loadRequestsJSON();
            if (req.getId() <= 0) {
                req.setId(nextRequestId());
            }
            requests.put(requestToJSON(req));
            writeJsonArray(REQUESTS_FILE, requests);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return req;
    }

    public static synchronized List<ExchangeRequest> loadRequests() {
        List<ExchangeRequest> requests = new ArrayList<>();
        try {
            JSONArray array = loadRequestsJSON();
            for (int i = 0; i < array.length(); i++) {
                requests.add(jsonToRequest(array.getJSONObject(i)));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return requests;
    }

    public static synchronized void saveRequests(List<ExchangeRequest> requests) {
        JSONArray array = new JSONArray();
        for (ExchangeRequest request : requests) {
            array.put(requestToJSON(request));
        }

        try {
            writeJsonArray(REQUESTS_FILE, array);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static synchronized void deleteExchangeRequest(int id) {
        List<ExchangeRequest> requests = loadRequests();
        requests.removeIf(request -> request.getId() == id);
        saveRequests(requests);
    }

    public static synchronized int nextRequestId() {
        int maxId = 0;
        for (ExchangeRequest request : loadRequests()) {
            maxId = Math.max(maxId, request.getId());
        }
        return maxId + 1;
    }

    private static synchronized JSONArray loadApartmentsJSON() {
        ensureStorage();
        try {
            String content = Files.readString(APARTMENTS_FILE, StandardCharsets.UTF_8);
            return new JSONArray(content);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static synchronized JSONArray loadRequestsJSON() {
        ensureStorage();
        try {
            String content = Files.readString(REQUESTS_FILE, StandardCharsets.UTF_8);
            return new JSONArray(content);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static JSONObject apartmentToJSON(Apartment apt) {
        JSONObject obj = new JSONObject();
        obj.put("id", apt.getId());
        obj.put("rooms", apt.getRooms());
        obj.put("area", apt.getArea());
        obj.put("floor", apt.getFloor());
        obj.put("district", apt.getDistrict());
        obj.put("description", apt.getDescription() == null ? "" : apt.getDescription());
        obj.put("photos", new JSONArray(apt.getPhotos()));
        obj.put("createdAt", apt.getCreatedAt());
        return obj;
    }

    private static Apartment jsonToApartment(JSONObject obj) {
        Apartment apt = new Apartment();
        apt.setId(obj.optInt("id", 0));
        apt.setRooms(obj.getInt("rooms"));
        apt.setArea(obj.getDouble("area"));
        apt.setFloor(obj.getInt("floor"));
        apt.setDistrict(obj.optString("district", ""));
        apt.setDescription(obj.optString("description", ""));
        if (obj.has("createdAt")) {
            apt.setCreatedAt(obj.getLong("createdAt"));
        }

        List<String> photos = new ArrayList<>();
        JSONArray photoArray = obj.optJSONArray("photos");
        if (photoArray != null) {
            for (int i = 0; i < photoArray.length(); i++) {
                photos.add(photoArray.getString(i));
            }
        }
        apt.setPhotos(photos);
        return apt;
    }

    private static JSONObject requestToJSON(ExchangeRequest req) {
        JSONObject obj = new JSONObject();
        obj.put("id", req.getId());
        obj.put("desired", apartmentToJSON(req.getDesired()));
        obj.put("available", apartmentToJSON(req.getAvailable()));
        obj.put("createdAt", req.getCreatedAt());
        return obj;
    }

    private static ExchangeRequest jsonToRequest(JSONObject obj) {
        ExchangeRequest req = new ExchangeRequest();
        req.setId(obj.optInt("id", 0));
        req.setDesired(jsonToApartment(obj.getJSONObject("desired")));
        req.setAvailable(jsonToApartment(obj.getJSONObject("available")));
        if (obj.has("createdAt")) {
            req.setCreatedAt(obj.getLong("createdAt"));
        }
        return req;
    }

    private static void ensureStorage() {
        try {
            Files.createDirectories(DATA_DIR);
            initializeFile(APARTMENTS_FILE);
            initializeFile(REQUESTS_FILE);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void initializeFile(Path file) throws IOException {
        if (!Files.exists(file)) {
            Files.writeString(file, "[]", StandardCharsets.UTF_8);
        }
    }

    private static void writeJsonArray(Path file, JSONArray array) throws IOException {
        Files.writeString(file, array.toString(2), StandardCharsets.UTF_8);
    }
}
