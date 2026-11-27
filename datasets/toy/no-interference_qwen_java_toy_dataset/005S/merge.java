class Discount {
    public double apply(double price) {
        double result = price;
        if (price <= 0) {
            return 0;
        }
        result = result * 0.95;
        if (result > 1000) {
            result = result - 50;
        }
        return result;
    }
}
