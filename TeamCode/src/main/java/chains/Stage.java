package chains;

import java.util.function.Supplier;

import utility.Timer;

public class Stage {
    private final Runnable setup;
    private final Runnable loop;
    public final Supplier<Boolean> loopCondition;
    public final Timer timer;
    /** Runs when the stage finishes or is cancelled, use safe code */
    private final Runnable alwaysRunsAtEnd;

    public Stage(Runnable setup, Supplier<Boolean> loopCondition, Runnable loop, Runnable alwaysRunsAtEnd) {
        timer = new Timer();
        this.setup = setup;
        this.loop = loop;
        this.loopCondition = loopCondition;
        this.alwaysRunsAtEnd = alwaysRunsAtEnd;
    }

    public Stage(Runnable setup, double seconds, Runnable loop, Runnable alwaysRunsAtEnd){
        timer = new Timer();
        this.setup = setup;
        this.loop = loop;
        this.loopCondition = () -> timer.seconds() < seconds;
        this.alwaysRunsAtEnd = alwaysRunsAtEnd;
    }

    public Stage(Runnable setup, Supplier<Double> seconds, Runnable loop, Runnable alwaysRunsAtEnd, boolean sus){
        timer = new Timer();
        this.setup = setup;
        this.loop = loop;
        this.loopCondition = () -> timer.seconds() < seconds.get();
        this.alwaysRunsAtEnd = alwaysRunsAtEnd;
    }

    public void start(){
        setup.run();
        timer.reset();
    }

    public boolean isFinished(){
        return !loopCondition.get();
    }

    public void loop(){
        loop.run();
    }

    public void end(){
        alwaysRunsAtEnd.run();
    }

}
