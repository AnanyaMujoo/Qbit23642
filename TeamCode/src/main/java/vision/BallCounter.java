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
    public static double BOTTOM_ZONE = 70;  // A ball must be last seen this close to the bottom.
    public static double SIDE_MARGIN = 40;  // Balls this close to the left or right edge missed the intake.
    public static double MAX_JUMP = 60;     // Farthest a ball can move between two pictures.
    public static double GONE_SEC = 0.2;    // Unseen for this long means it's really gone.

    private static class Track {
        Ball ball;
        double lastSeen;
        boolean matched;
    }

    private final List<Track> tracks = new ArrayList<>();
    private List<Ball> lastBalls;
    private int count;

    public int getCount() { return count; }

    public void reset() {
        count = 0;
        tracks.clear();
    }

    /** Call every loop with the time in seconds. Returns true when at least one more ball went in. */
    public boolean update(List<Ball> balls, boolean intakeOn, double now) {
        if (balls == lastBalls) return false; // No new picture yet.
        lastBalls = balls;

        for (Track track : tracks) track.matched = false;
        for (Ball ball : balls) {
            Track track = closestTrack(ball);
            if (track == null) {
                track = new Track();
                tracks.add(track);
            }
            track.ball = ball;
            track.lastSeen = now;
            track.matched = true;
        }

        int before = count;
        Iterator<Track> iterator = tracks.iterator();
        while (iterator.hasNext()) {
            Track track = iterator.next();
            if (now - track.lastSeen < GONE_SEC) continue;
            boolean wentIn = intakeOn && leftThroughBottom(track.ball);
            if (wentIn) count++;
            RobotLog.ii("BallCounter", "%s gone at x=%.0f y=%.0f, intake %s, counted=%b, total=%d",
                    track.ball.type, track.ball.x, track.ball.y, intakeOn ? "on" : "off", wentIn, count);
            iterator.remove();
        }
        return count > before;
    }

    private static boolean leftThroughBottom(Ball ball) {
        return ball.y > BallCamera.HEIGHT - BOTTOM_ZONE
                && ball.x > SIDE_MARGIN && ball.x < BallCamera.WIDTH - SIDE_MARGIN;
    }

    private Track closestTrack(Ball ball) {
        Track closest = null;
        double closestJump = MAX_JUMP;
        for (Track track : tracks) {
            if (track.matched || track.ball.type != ball.type) continue;
            double jump = Math.hypot(track.ball.x - ball.x, track.ball.y - ball.y);
            if (jump < closestJump) {
                closestJump = jump;
                closest = track;
            }
        }
        return closest;
    }
}
