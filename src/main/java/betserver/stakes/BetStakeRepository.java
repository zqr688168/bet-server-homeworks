package betserver.stakes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;

public final class BetStakeRepository {
    // offer -> customer -> max stake for that pair
    private final ConcurrentHashMap<Integer, ConcurrentHashMap<Integer, Integer>> stakesByOffer = new ConcurrentHashMap<>();

    public void putStake(int betOfferId, int customerId, int stake) {
        stakesByOffer
                .computeIfAbsent(betOfferId, k -> new ConcurrentHashMap<>())
                .merge(customerId, stake, Math::max);
    }

    public String getHighStakesCsv(int betOfferId) {
        ConcurrentHashMap<Integer, Integer> byCustomer = stakesByOffer.get(betOfferId);
        if (byCustomer == null || byCustomer.isEmpty()) {
            return "";
        }

        List<Map.Entry<Integer, Integer>> snapshot = new ArrayList<>(byCustomer.entrySet());

        Comparator<StakeEntry> byStakeDesc = (a, b) -> {
            int cmp = Integer.compare(b.stake, a.stake);
            if (cmp != 0) return cmp;
            return Integer.compare(a.customerId, b.customerId);
        };

        Comparator<StakeEntry> worstFirst = (a, b) -> {
            int byStakeAsc = Integer.compare(a.stake, b.stake);
            if (byStakeAsc != 0) return byStakeAsc;
            return Integer.compare(b.customerId, a.customerId);
        };

        PriorityQueue<StakeEntry> heap = new PriorityQueue<>(20, worstFirst);
        for (var e : snapshot) {
            StakeEntry entry = new StakeEntry(e.getKey(), e.getValue());
            if (heap.size() < 20) {
                heap.add(entry);
            } else {
                StakeEntry worst = heap.peek();
                if (worst != null && byStakeDesc.compare(entry, worst) < 0) {
                    heap.poll();
                    heap.add(entry);
                }
            }
        }

        List<StakeEntry> top = new ArrayList<>(heap);
        top.sort(byStakeDesc);

        if (top.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < top.size(); i++) {
            StakeEntry e = top.get(i);
            if (i > 0) sb.append(',');
            sb.append(e.customerId).append('=').append(e.stake);
        }
        return sb.toString();
    }

    private static final class StakeEntry {
        final int customerId;
        final int stake;

        StakeEntry(int customerId, int stake) {
            this.customerId = customerId;
            this.stake = stake;
        }
    }
}
