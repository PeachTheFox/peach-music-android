package app.peach.music;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class QueueOrderTest {
    @Test public void everyToggleProducesADifferentValidPermutation(){
        Random random=new Random(42);int[] order={3,1,2,4,0};
        for(int i=0;i<200;i++){int[] before=order.clone();order=QueueOrder.reshuffle(order,random);assertFalse(Arrays.equals(before,order));assertTrue(QueueOrder.permutation(order,5));}
    }
    @Test public void randomIdentityResultIsChangedWithoutMutatingPreviousOrder(){
        int[] previous={2,0,3,1};Random identity=new Random(){@Override public int nextInt(int bound){return bound-1;}};
        assertArrayEquals(new int[]{0,2,3,1},QueueOrder.reshuffle(previous,identity));assertArrayEquals(new int[]{2,0,3,1},previous);
    }
    @Test public void emptySingleAndTwoOccurrenceQueuesAreHandled(){
        Random random=new Random(8);assertArrayEquals(new int[]{},QueueOrder.reshuffle(new int[]{},random));assertArrayEquals(new int[]{0},QueueOrder.reshuffle(new int[]{0},random));
        assertArrayEquals(new int[]{1,0},QueueOrder.reshuffle(new int[]{0,1},random));assertArrayEquals(new int[]{0,1},QueueOrder.reshuffle(new int[]{1,0},random));
    }
    @Test public void restoresExactOrderWithRepeatedTrackOccurrences(){assertArrayEquals(new int[]{3,1,2,4,0},QueueOrder.restore(new int[]{3,1,2,4,0},5,List.of(0,1,2,3,4)));}
    @Test public void removesUnavailableOccurrencesWithoutReshuffling(){assertArrayEquals(new int[]{1,2,0},QueueOrder.restore(new int[]{3,1,2,4,0},5,List.of(0,2,4)));}
    @Test public void rejectsInvalidAndLegacyOrders(){assertNull(QueueOrder.restore(new int[]{},3,List.of(0,1,2)));assertFalse(QueueOrder.permutation(new int[]{0,0,2},3));assertFalse(QueueOrder.permutation(new int[]{0,-1,2},3));assertFalse(QueueOrder.permutation(new int[]{0,1,3},3));assertTrue(QueueOrder.permutation(new int[]{},0));}
}
