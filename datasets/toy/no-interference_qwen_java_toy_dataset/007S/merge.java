class Feature {
    private boolean enabled = true;

    public boolean isEnabled() { return enabled; }

    public String name() { return "search"; }
}

class Device {
    private boolean enabled = false;

    public boolean isEnabled() { return enabled; }

    public String model() { return "X100"; }
}
