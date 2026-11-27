class Monitor {
    public double average(double[] v) {
        double sum = 0;
        for (double x : v) sum += x;
        return sum / v.length;
    }

    public boolean cpuAlert(double[] loads) {
        double threshold = 80.0;
        return average(loads) > threshold;
    }

    public boolean memAlert(double[] usage) {
        double threshold = 90.0;
        return average(usage) > threshold;
    }
}
