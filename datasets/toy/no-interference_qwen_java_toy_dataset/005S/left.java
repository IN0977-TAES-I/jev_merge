class Discount {
    public double apply(double price) {
        double result = price;
        if (price <= 0) {
            return 0;
        }
        result = result * 0.95;
        return result;
    }

    
}
