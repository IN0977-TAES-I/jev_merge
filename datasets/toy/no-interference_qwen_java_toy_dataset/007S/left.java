class Feature {
    private boolean enabled = true;

    public boolean isEnabled() { return enabled; }

    public String name() { return "search"; }
}

class Device {
    public String model() { return "X100"; }
}
