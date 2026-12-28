package robotparts.electronics;

public abstract class Electronic {

    // True while chains and part updates run. They can move a part that a chain is using.
    private static boolean hasAccess = false;

    private boolean usedByChain = false;
    private boolean disabled = false;

    public static void runWithAccess(Runnable code){
        boolean before = hasAccess;
        hasAccess = true;
        try {
            code.run();
        } finally {
            hasAccess = before;
        }
    }

    public void startChainUse(){ usedByChain = true; }
    public void endChainUse(){ usedByChain = false; }

    public void disable(){ disabled = true; }

    protected boolean canMove(){ return !disabled && (!usedByChain || hasAccess); }

    public void stop(){}


}
