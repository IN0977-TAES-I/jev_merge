class Report {
    public String title() {
        return "Quarterly report";
    }

    public String format(double value) {
        return "$" + String.format("%.2f", value);
    }

    public String format(int d, int m, int y) {
        return d + "/" + m + "/" + y;
    }
}
