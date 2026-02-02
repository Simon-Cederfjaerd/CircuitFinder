import java.io.PrintWriter;
import java.util.ArrayList;

public class Circuit implements Comparable<Circuit>{
    public static double rho = 1.2;
    private final ArrayList<Edge> edges;
    private final Node start;
    private double capacity;
    private double bestCapFound;
    private boolean assignedCapacity;
    private double gain;
    private int checkSum;

    public Circuit(Node start, ArrayList<Edge> edges) {
        this.start = start;
        this.edges = edges;
        this.assignedCapacity = false;

        // Verify that the circuit starts and ends at its start.
        if (verifyPath()){
            // Good
        }
        else{
            printErrorCirtucit();
        }
        if (start == null){

        }
    }

    private boolean verifyPath(){
        if (!((edges.getFirst().getV1().equals(start) || edges.getFirst().getV2().equals(start))
                && edges.getLast().getV1().equals(start) || edges.getLast().getV2().equals(start))) {
            System.out.println("Error: Invalid circuit created, wrong start/end.");
            System.out.println("Printing circuit.");
            return false;
        }
        else{
            // Iterating over edges to verify that the path is reasonable and mode is unique.
            String mode = edges.getFirst().getMode();
            Node v1 = start;
            Node v2;
            checkSum = 0;
            for (Edge e : edges){
                checkSum += e.getID();
                v2 = e.getOtherNode(v1);
                if (v2 == null){
                    System.out.println("Error finding other node from node " + v1.getId() + " on edge: " + e.getV1().getId() + " to " + e.getV2().getId());
                    System.out.println("Printing circuit.");
                    return false;
                }
                v1 = v2;
            }
        }
        return true;
    }

    /*
     * Computes an expectation of how much we think the circuit will improve the total cost.
     * Does this by testing all choices for capacities and evaluating the gain.
     */
    public double expectedGain(){
        ArrayList<Double> potentialCapacities = new ArrayList<>();
        Node v1 = start;
        // Move along the circuit and find the options for the capacity used.
        double c;
        for (Edge e : edges){
            c = e.getOutgoingTrafficDiff(v1);
            // We can't have a negative capacity on a circuit.
            if (c > 0){
                if (!potentialCapacities.contains(c)){
                    potentialCapacities.add(c);
                }
            }
            v1 = e.getOtherNode(v1);
        }
        if (potentialCapacities.isEmpty()){
            bestCapFound = 0;
            return 0;
        }

        // Find the best capacity, defaulting to 0 if all are bad or no valid value exists.
        ArrayList<Double> goodsInFlow = getGoodsInFlow();
        ArrayList<Double> goodsAgainst = getGoodsAgainst();
        ArrayList<Double> lengths = getLengths();

        double bestCapacity = 0.0;
        double expectedGain = 0.0;
        for (double cap : potentialCapacities){
            double g = gain(cap, goodsInFlow, goodsAgainst, lengths);
            if (g > expectedGain){
                expectedGain = g;
                bestCapacity = cap;
            }
        }
        bestCapFound = bestCapacity;
        return expectedGain;
    }

    /*
     *  Assigns the best capacity found and returns the gain from setting it.
     */
    public void assignOptimumCapacity(){
        if (assignedCapacity){
            System.out.println("ERROR: Tried to assign capacity twice.");
        }
        else{
            assignedCapacity = true;
            double g = expectedGain(); // Running this sets bestCapFound.
            assignCapacityIncrease(bestCapFound);
            gain = g;
        }
    }

    /*
     * Computes the cost of the transport through the circuit actually using it.
     */
    public double circuitCost(){
        double distance = 0;
        for (Edge e : edges){
            distance += e.getLength();
        }
        return distance * capacity * rho;
    }

    public double circuitCost(double cap){
        double distance = 0;
        for (Edge e : edges){
            distance += e.getLength();
        }
        return distance * cap * rho;
    }

    // This might seem overdone, but it's extremely clear for debugging purposes.
    public double gain(double cap, ArrayList<Double> goodsInFlow,
                       ArrayList<Double> goodsAgainst, ArrayList<Double> lengths){

        // Compute c_D^noCircuit
        double noCircCost = 0;
        for (Edge e : edges) {
            // Add the doubling for symmetry.
            noCircCost += (2 * e.getCost());
        }
        // Compute c_D,k
        double capIncludeCost = 0;
        double increase;
        double edgeInFlow;
        double edgeAgainst;
        double len;
        for (int i = 0; i < edges.size(); i++){
            len = lengths.get(i);
            edgeInFlow = goodsInFlow.get(i) - cap;
            edgeAgainst = goodsAgainst.get(i);
            if (edgeInFlow > edgeAgainst){
                increase = 2 * edgeInFlow * len;
            }
            else{
                increase = 2 * edgeAgainst * len;
            }
            capIncludeCost += increase;
        }
        // Compute the cost of the circuit itself.
        double circCost = circuitCost(cap);
        double afterCircCost = circCost + capIncludeCost;

        return noCircCost - afterCircCost;
    }

    public ArrayList<Double> getGoodsInFlow(){
        ArrayList<Double> goodsInFlow = new ArrayList<>();
        Node v1 = start;
        Node v2;
        for (Edge e : edges){
            v2 = e.getOtherNode(v1);
            // Direction forwards
            double t = e.getTrafficInDirection(v1, v2);
            goodsInFlow.add(t);
            v1 = v2;
        }
        return goodsInFlow;
    }
    public boolean allZeroFlow(){
        boolean allZeroFlow = true;
        for (double d: getGoodsInFlow()){
            if (d != 0){allZeroFlow = false;}
        }
        for (double d: getGoodsAgainst()){
            if (d != 0){allZeroFlow = false;}
        }
        return allZeroFlow;
    }

    public ArrayList<Double> getGoodsAgainst(){
        ArrayList<Double> goodsInFlow = new ArrayList<>();
        Node v1 = start;
        Node v2;
        for (Edge e : edges){
            v2 = e.getOtherNode(v1);
            // Direction reversed.
            double t = e.getTrafficInDirection(v2, v1);
            goodsInFlow.add(t);
            v1 = v2;
        }
        return goodsInFlow;
    }

    private ArrayList<Double> getLengths(){
        ArrayList<Double> lengths = new ArrayList<>();
        for  (Edge e : edges){
            lengths.add(e.getLength());
        }
        return lengths;
    }

    public void assignCapacityIncrease(double cap){
        this.capacity = cap;
        Node v1 = start;
        Node v2;
        // Move along the circuit and reduce the traffic by the capacity.
        for (Edge e : edges){
            v2 = e.getOtherNode(v1);
            try{
                e.removeTrafficInCircuit(cap, v1, v2);
            }
            catch (WrongNodeForTrafficException err){
                System.out.println("Could not add traffic for edge from " + e.getV1().getId() + " to " + e.getV2().getId());
                System.out.println("Nodes given: " + v1.getId() + " and " + v2.getId());
            }
            v1 = v2;
        }
    }

    public ArrayList<Edge> getEdges(){return edges;}
    public Node getStart(){return start;}
    public double getGain(){return gain;}
    public int getChecksum(){return checkSum;}
    public double getCapacity(){return capacity;}

    @Override
    public int compareTo(Circuit c) {
        return Double.compare(this.expectedGain(), c.expectedGain());
    }

    public void printCircuit(PrintWriter p, boolean mode){
        Node v = start;
        p.printf("%f, ", capacity);
        p.printf("%d ", v.getId());
        for (Edge e : edges) {
            v = e.getOtherNode(v);
            p.printf(", %d", v.getId());
        }
        if(mode){
            p.printf(", Type: " + edges.getFirst().getMode() + ", Capacity: " + capacity + ", Gain: " + gain);
        }
        p.printf("\n");
    }

    public void printCircuit(){
        Node v = start;
        System.out.printf("%d ", v.getId());
        for (Edge e : edges) {
            v = e.getOtherNode(v);
            System.out.printf(", %d", v.getId());
        }
        System.out.printf(", Type: " + edges.getFirst().getMode() + ", Capacity: " + capacity + ", Gain: " + gain);
        System.out.print("\n");
    }

    public void printErrorCirtucit(){
        for (Edge e : edges) {
            System.out.println("Edge: " + e.getV1().getId() + " to " + e.getV2().getId());
        }
    }

    public boolean equals(Circuit c){
        // Small speedup
        if (checkSum != c.getChecksum())
            return false;
        boolean result = false;
        boolean discrepancy = false;
        if(c.getStart().equals(start)){
            ArrayList<Edge> otherEdges = c.getEdges();
            if (edges.size() == otherEdges.size()){
                for (int i = 0; i < otherEdges.size(); i++){
                    if (!edges.get(i).equals(otherEdges.get(i))){
                        discrepancy = true;
                    }
                }
                if (!discrepancy){
                    result = true;
                }
            }
        }
        return result;
    }
}
