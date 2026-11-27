class Order {
    private double total = 0;

    public void addItem(double price) {
        total = total + price;
        logItem(price);
    }

    private void logItem(double price) {
        System.out.println("item added, total now " + price);
    }

    public double getTotal() { return total; }
}
