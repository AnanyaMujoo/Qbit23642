package vision;

import com.qualcomm.robotcore.util.RobotLog;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Counts balls that leave through the bottom of the picture, where the intake is.
 * It follows each ball from one picture to the next so the same ball isn't counted twice.
 */
public class BallCounter {

    // All in pixels. The picture is 320 wide and 240 high, and y = 240 is the bottom.
    public static double BOTTOM_ZONE = 100; // A ball must be last seen this close to the bottom.
    public static double SIDE_MARGIN = 70;  // Balls this close to the left or right edge missed the intake.
    public static double MAX_JUMP = 60;     // Farthest a ball can move between two pictures.
    public static double MAX_JUMP_UP = 25;  // Farthest it can move back up. More than this means it's the next ball.
    public static double GONE_SEC = 0.2;    // Unseen for this long means it's really gone.

    // A ball that shows up again this soon and this close was only hidden, so its count is taken back.
    public static double BACK_SEC = 0.3, BACK_DISTANCE = 15;

    private static final double PATH_TOP = 80; // Balls lower than this get their path logged.

    private static class Track {
        int id;
        Ball ball;
        double lastSeen, countedAt;
        boolean matched;
    }

    private final List<Track> tracks = new ArrayList<>();
    private final List<Track> counted = new ArrayList<>(); // Counted in the last BACK_SEC.
    private List<Ball> lastBalls;
    private int count;
    private int nextId = 1;

    public int getCount() { return count; }

    public void reset() {
        count = 0;
        tracks.clear();
        counted.clear();
    }

    /** Call every loop with the time in seconds. Returns true when at least one more ball went in. */
    public boolean update(List<Ball> balls, boolean intakeOn, double now) {
        if (balls == lastBalls) return false; // No new picture yet.
        lastBalls = balls;

        counted.removeIf(track -> now - track.countedAt > BACK_SEC);
        for (Track track : tracks) track.matched = false;
        for (Ball ball : balls) {
            Track track = closestTrack(ball);
            if (track == null) track = takeBack(ball);
            if (track == null) {
                track = new Track();
                track.id = nextId++;
                tracks.add(track);
            }
            track.ball = ball;
            track.lastSeen = now;
            track.matched = true;
            if (ball.y > PATH_TOP) {
                RobotLog.ii("BallPath", "#%d %s x=%.0f y=%.0f radius=%.0f time=%.3f",
                        track.id, ball.type, ball.x, ball.y, ball.radius, now);
            }
        }

        int before = count;
        Iterator<Track> iterator = tracks.iterator();
        while (iterator.hasNext()) {
            Track track = iterator.next();
            if (now - track.lastSeen < GONE_SEC) continue;
            boolean wentIn = intakeOn && leftThroughBottom(track.ball);
            if (wentIn) {
                count++;
                track.countedAt = now;
                counted.add(track);
            }
            RobotLog.ii("BallCounter", "#%d %s gone at x=%.0f y=%.0f, intake %s, counted=%b, total=%d",
                    track.id, track.ball.type, track.ball.x, track.ball.y, intakeOn ? "on" : "off", wentIn, count);
            iterator.remove();
        }
        return count > before;
    }

    private static boolean leftThroughBottom(Ball ball) {
        return ball.y > BallCamera.HEIGHT - BOTTOM_ZONE
                && ball.x > SIDE_MARGIN && ball.x < BallCamera.WIDTH - SIDE_MARGIN;
    }

    /** If this ball was just counted, takes the count back and keeps following it. */
    private Track takeBack(Ball ball) {
        for (Track track : counted) {
            if (track.ball.type != ball.type) continue;
            if (Math.hypot(track.ball.x - ball.x, track.ball.y - ball.y) > BACK_DISTANCE) continue;
            counted.remove(track);
            tracks.add(track);
            count--;
            RobotLog.ii("BallCounter", "#%d %s came back at x=%.0f y=%.0f, total=%d",
                    track.id, ball.type, ball.x, ball.y, count);
            return track;
        }
        return null;
    }

    private Track closestTrack(Ball ball) {
        Track closest = null;
        double closestJump = MAX_JUMP;
        for (Track track : tracks) {
            if (track.matched || track.ball.type != ball.type) continue;
            if (track.ball.y - ball.y > MAX_JUMP_UP) continue;
            double jump = Math.hypot(track.ball.x - ball.x, track.ball.y - ball.y);
            if (jump < closestJump) {
                closestJump = jump;
                closest = track;
            }
        }
        return closest;
    }
}
