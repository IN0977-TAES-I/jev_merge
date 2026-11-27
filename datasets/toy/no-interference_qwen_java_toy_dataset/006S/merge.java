class Order {
    private double total = 0;

    public void addItem(double price) {
        countItem();
        total = total + price;
        logItem(price);
    }

    private void logItem(double price) {
        System.out.println("item added, total now " + price);
    }

    private void countItem() {
        System.out.println("counter updated");
    }

    public double getTotal() { return total; }
}
