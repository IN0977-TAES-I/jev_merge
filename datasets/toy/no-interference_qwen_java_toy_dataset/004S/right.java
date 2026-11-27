class Report {
    public String title() {
        return "Quarterly report";
    }

    public String format(double value) {
        return "$" + String.format("%.2f", value);
    }
}
