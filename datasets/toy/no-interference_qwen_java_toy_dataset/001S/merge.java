class Inventory {
    private int stock = 0;

    public void setStock(int s) { this.stock = s; }
    public int getStock() { return stock; }

    public boolean isValid(int qty) {
        return qty > 0 && qty <= stock;
    }

    public boolean isValid() {
        return stock >= 0;
    }
}
