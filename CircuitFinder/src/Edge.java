public class Edge {
    private final String mode;
    private final Node v1;
    private final Node v2;
    private final double length;
    private double traffic12;
    private double traffic21;
    private final int id;
    private double preCost;

    public Edge(String mode, Node v1, Node v2, double length, int id) {
        if (v1 == null || v2 == null){
            System.out.println("ERROR: Trying to create edge with NULL nodes.");
        }
        if (v1.equals(v2)){
            System.out.println("ERROR: Trying to make edge from node to itself.");
        }
        traffic12 = 0;
        traffic21 = 0;
        this.mode = mode;
        this.v1 = v1;
        this.v2 = v2;
        this.length = length;
        this.id = id;
    }

    public void addTraffic(double traffic, Node origin, Node destination) throws WrongNodeForTrafficException, NegativeTrafficException {
        if (v1.equals(origin) &&  v2.equals(destination)){
            if (traffic12 < 0){
                throw new NegativeTrafficException("Error: Traffic is now negative:");
            }
            this.traffic12 += traffic;
        }
        else if (v2.equals(origin) && v1.equals(destination)){
            if (traffic21 < 0){
                throw new NegativeTrafficException("Error: Tried adding negative traffic.");
            }
            this.traffic21 += traffic;
        }
        else{
            throw new WrongNodeForTrafficException("ERROR: Tried to add traffic to an edge from a non-adjacent node.");
        }
    }

    /*
     * Used to remove traffic when capacity is added.
     */
    public void removeTrafficInCircuit(double capacity, Node origin, Node destination) throws WrongNodeForTrafficException{
        if (v1.equals(origin) &&  v2.equals(destination)){
            this.traffic12 -= capacity;
            if (traffic12 < 0){
                traffic12 = 0;
            }
        }
        else if (v2.equals(origin) && v1.equals(destination)){
            this.traffic21 -= capacity;
            if (traffic21 < 0){
                traffic21 = 0;
            }
        }
        else{
            throw new WrongNodeForTrafficException("ERROR: Tried to add traffic to an edge from a non-adjacent node.");
        }
    }

    public Node getV1() {return v1;}
    public Node getV2() {return v2;}

    /*
     * Computes the cost of the traffic along a link as the maximum of the directional travel.
     * Note that it lacks the factor 2 which will be added by symmetry in main.
     */
    public double getCost() {
        //TODO: ADD MULTIPLIERS FOR DIFFERENT MODES
        double modeOfTransportCostMultiplier = 1;
        if (mode.equals("Road")) {modeOfTransportCostMultiplier = 1;}
        if (traffic12 > traffic21) {
            return traffic12 * length * modeOfTransportCostMultiplier;
        }
        else{
            return traffic21 * length * modeOfTransportCostMultiplier;
        }
    }

    public double getLength() {return length;}

    public String getMode() {return mode;}
    public int getID() {return id;}

    public boolean equalLink(Edge edge) {
        if(mode.equals(edge.getMode())){
            if (v1.equals(edge.getV1()) && v2.equals(edge.getV2())){
                return true;
            }
            if (v1.equals(edge.getV2()) && v2.equals(edge.getV1())){
                return true;
            }
        }
        return false;
    }

    public Node getOtherNode(Node v) {
        if(v.equals(v1)){return v2;}
        else if (v.equals(v2)){return v1;}
        else{
            System.out.println("ERROR: getOtherNode fed node not in edge.");
            return null;
        }
    }

    public double getOutgoingTrafficDiff(Node orig){
        if (orig.equals(v1)){
            return traffic12 - traffic21;
        }
        else if (orig.equals(v2)){
            return traffic21 - traffic12;
        }
        else{
            System.out.println("ERROR! getOutgoingTrafficDiff got node not connected to edge.");
            return 0;
        }
    }

    public boolean equals(Edge edge) {
        return (id == edge.getID());
    }

    public double getTraffic12() {return traffic12;}
    public double getTraffic21() {return traffic21;}
    public double getTrafficInDirection(Node orig, Node dest){
        if (orig.equals(v1) && dest.equals(v2)){
            return traffic12;
        }
        else if (orig.equals(v2) && dest.equals(v1)){
            return traffic21;
        }
        else{
            System.out.println("ERROR: getTrafficInDirection got node not connected to edge.");
            return 0;
        }
    }

    public double getTotalTraffic(){
        return traffic12 + traffic21;
    }

    /*
     * Copies the edges parameters into a new edge where n1 replaces v1, n2 replaces v2.
     */
    public Edge edgeCopy(Node n1, Node n2) {
        Edge e = new Edge("copy" + mode, n1, n2, length, id);
        try{
            e.addTraffic(traffic12, n1, n2);
            e.addTraffic(traffic21, n2, n1);
        } catch (NegativeTrafficException ex) {
            System.out.println("Error: Could not make copy");
        } catch (WrongNodeForTrafficException ex) {
            System.out.println("Error: Could not make copy");
        }

        return e;
    }
}
