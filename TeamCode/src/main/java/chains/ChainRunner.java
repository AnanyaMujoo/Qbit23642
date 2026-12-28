package chains;

import java.util.ArrayDeque;

import robotparts.electronics.Electronic;

/**
 * Runs chains one stage at a time. update() is called once every loop, so a stage
 * must never wait or sleep. Use the stage's seconds or condition to make it last.
 */
public class ChainRunner {

    private final ArrayDeque<Stage> waitingStages = new ArrayDeque<>();
    private Stage currentStage = null;

    public void addChain(Chain chain){
        waitingStages.addAll(chain.getStages());
    }

    public void update(){
        if(currentStage == null){
            startNextStage();
        }
        // Quick stages finish right away, so several can run in one loop.
        while(currentStage != null && currentStage.isFinished()){
            endCurrentStage();
            startNextStage();
        }
        if(currentStage != null){
            currentStage.loop();
        }
    }

    /** Stops the current stage, which stops its robot parts, and drops the rest of the chain. */
    public void cancel(){
        waitingStages.clear();
        Electronic.runWithAccess(this::endCurrentStage);
    }

    public boolean areChainsRunning(){
        return currentStage != null || !waitingStages.isEmpty();
    }

    private void startNextStage(){
        currentStage = waitingStages.poll();
        if(currentStage != null){
            currentStage.start();
        }
    }

    private void endCurrentStage(){
        if(currentStage != null){
            Stage stage = currentStage;
            currentStage = null;
            stage.end();
        }
    }
}
