package chains;

import static global.Common.chainRunner;

import java.util.function.Supplier;

public interface ChainMaker extends Supplier<Chain>, Runnable {
    @Override
    default void run(){
        chainRunner.get().cancel();
        chainRunner.get().addChain(get());
    }
}
