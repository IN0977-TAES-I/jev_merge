class WeekdayName {
    public static String of(int day) {
        switch (day) {
            case 1: return "Monday";
            case 2: return "Tuesday";
            case 3: return "Wednesday";
            default: return "unknown";
            case 6: return "Saturday";
            case 7: return "Sunday";
        }
    }
}
