import java.util.ArrayList;
import java.util.List;

public class Apartment {
    private int id;
    private int rooms;
    private double area;
    private int floor;
    private String district;
    private List<String> photos; // Base64 або посилання на фото
    private String description;
    private long createdAt;

    public Apartment() {
        this.photos = new ArrayList<>();
        this.createdAt = System.currentTimeMillis();
    }

    public Apartment(int id, int rooms, double area, int floor, String district) {
        this.id = id;
        this.rooms = rooms;
        this.area = area;
        this.floor = floor;
        this.district = district;
        this.photos = new ArrayList<>();
        this.createdAt = System.currentTimeMillis();
    }

    // Getters & Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getRooms() { return rooms; }
    public void setRooms(int rooms) { this.rooms = rooms; }

    public double getArea() { return area; }
    public void setArea(double area) { this.area = area; }

    public int getFloor() { return floor; }
    public void setFloor(int floor) { this.floor = floor; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public List<String> getPhotos() { return photos; }
    public void setPhotos(List<String> photos) { this.photos = photos; }
    public void addPhoto(String photo) { this.photos.add(photo); }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    @Override
    public String toString() {
        return "Кімнат: " + rooms + ", Площа: " + area + ", Поверх: " + floor + ", Район: " + district;
    }
}