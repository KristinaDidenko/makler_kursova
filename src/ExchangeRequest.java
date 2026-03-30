public class ExchangeRequest {
    private int id;
    private Apartment desired;
    private Apartment available;
    private long createdAt;

    public ExchangeRequest() {
        this.createdAt = System.currentTimeMillis();
    }

    public ExchangeRequest(int id, Apartment desired, Apartment available) {
        this.id = id;
        this.desired = desired;
        this.available = available;
        this.createdAt = System.currentTimeMillis();
    }

    // Getters & Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public Apartment getDesired() { return desired; }
    public void setDesired(Apartment desired) { this.desired = desired; }

    public Apartment getAvailable() { return available; }
    public void setAvailable(Apartment available) { this.available = available; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    @Override
    public String toString() {
        return "Бажана: " + desired + "\nНаявна: " + available;
    }
}