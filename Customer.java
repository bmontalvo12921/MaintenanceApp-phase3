public class Customer {
    private String phoneNumber;
    private String name;
    private String address;
    private String email;

    public Customer() {}

    public Customer(String phoneNumber, String name, String address, String email) {
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.address = address;
        this.email = email;
    }

    public String getPhoneNumber() { return phoneNumber; }
    public Customer setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; return this; }

    public String getName() { return name; }
    public Customer setName(String name) { this.name = name; return this; }

    public String getAddress() { return address; }
    public Customer setAddress(String address) { this.address = address; return this; }

    public String getEmail() { return email; }
    public Customer setEmail(String email) { this.email = email; return this; }

    @Override
    public String toString() {
        return String.format("%-15s | %-20s | %-30s | %s",
                phoneNumber == null ? "" : phoneNumber,
                name == null ? "" : name,
                address == null ? "" : address,
                email == null ? "" : email);
    }
}
