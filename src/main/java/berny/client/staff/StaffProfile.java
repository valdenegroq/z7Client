package berny.client.staff;

public class StaffProfile {
    public final String name;
    public Status status = Status.ABSENT;
    public int confidence;
    public long since;
    public double distance = -1;
    boolean seenListed, leaveConfirmed;
    long goneAt;
    public StaffProfile(String name) { this.name = name; }
}
