class Discount {
    public double apply(double price) {
        double result = price;
        result = result * 0.95;
         if (result > 1000) {
            result = result - 50;
        }
        return result;
    }
}
