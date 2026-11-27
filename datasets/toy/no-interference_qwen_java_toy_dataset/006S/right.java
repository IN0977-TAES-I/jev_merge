class Order {
    private double total = 0;

    public void addItem(double price) {
        countItem();
        total = total + price;
    }
    private void countItem() {
        System.out.println("counter updated");
    }

    public double getTotal() { return total; }
}
