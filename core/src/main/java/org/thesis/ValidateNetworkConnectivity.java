package org.thesis;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.matsim.api.core.v01.Id;
import org.matsim.api.core.v01.network.Link;
import org.matsim.core.network.NetworkUtils;
import org.matsim.core.network.algorithms.TransportModeNetworkFilter;
import org.matsim.core.network.io.MatsimNetworkReader;

/**
 * MATSim-authoritative connectivity check for routed car, bike and truck modes.
 *
 * Uses NetworkUtils.cleanNetwork() as NetworkRoutingProvider does. That
 * method accounts for DisallowedNextLinks, unlike ordinary node-level SCCs.
 * Only an in-memory copy is cleaned; the supplied network XML is unchanged.
 *
 * Usage: java -cp switzerland.jar org.thesis.ValidateNetworkConnectivity NETWORK.xml[.gz] [MODE...]
 * Exit 0: all checked modes valid; exit 2: at least one mode disconnected.
 */
public final class ValidateNetworkConnectivity {
    private ValidateNetworkConnectivity() {}

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: org.thesis.ValidateNetworkConnectivity NETWORK.xml[.gz] [MODE...]");
            System.exit(1);
        }

        var network = NetworkUtils.createNetwork();
        new MatsimNetworkReader(network).readFile(args[0]);
        boolean allPassed = true;

        // Filter and clean each mode independently, exactly as the routing
        // provider does. A single network read is sufficient for all modes.
        List<String> modes = (args.length == 1) ? List.of("car", "bike", "truck")
            : Arrays.asList(args).subList(1, args.length);
        for (String mode : modes) {
            var filtered = NetworkUtils.createNetwork();
            new TransportModeNetworkFilter(network).filter(filtered, Set.of(mode));

            int linksBefore = filtered.getLinks().size();
            int nodesBefore = filtered.getNodes().size();
            Set<Id<Link>> linkIdsBefore = new HashSet<>(filtered.getLinks().keySet());

            NetworkUtils.cleanNetwork(filtered, Set.of(mode));

            linkIdsBefore.removeAll(filtered.getLinks().keySet());
            List<String> removedIds = new ArrayList<>();
            for (Id<Link> id : linkIdsBefore) {
                removedIds.add(id.toString());
            }
            removedIds.sort(String::compareTo);

            int linksAfter = filtered.getLinks().size();
            int nodesAfter = filtered.getNodes().size();
            boolean passed = linksBefore == linksAfter && nodesBefore == nodesAfter;
            allPassed &= passed;

            System.out.printf(
                "MATSIM_CONNECTIVITY_CHECK mode=%s status=%s links=%d->%d nodes=%d->%d removed_link_ids=%s%n",
                mode, passed ? "PASS" : "FAIL", linksBefore, linksAfter,
                nodesBefore, nodesAfter, removedIds
            );
        }

        if (!allPassed) {
            System.exit(2);
        }
    }
}
