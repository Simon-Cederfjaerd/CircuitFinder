/* Software for use finding circuits for the Samgods model.
 * It is based on finding a naive solution to the initial problem where all deliveries are made using
 * the shortest path. After this it finds a group of circuits that might be potentially reasonable to use
 * and gives those circuits as input.
 *
 * Author: Simon Cederfjärd (c22scd@cs.umu.se, or if you prefer a slow reply sice0010@edu.umu.se)
 *
 * Usage: Change the input files used as parameters in fileMan() to match what your input. If the format is different
 *        change the indices read in readNodes, readEdges & readOrders.
 *        Modify ReadNodes if you want to include nodes outside of Sweden.
 */


import java.lang.String;
import java.io.File;
import java.util.Scanner;
import java.util.ArrayList;
import java.util.HashMap;

HashMap<Integer, Boolean> usedNums = new HashMap<>();
HashMap<Integer, Edge> edges = new HashMap<>();
HashMap<Integer, Edge> compressedEdges = new HashMap<>();
HashMap<Integer, Node> nodes = new HashMap<>();
HashMap<Integer, Node> compressedNodes;
HashMap<Integer, ArrayList<Order>> orderLists = new HashMap<>();
HashMap<String, Integer> numLinks = new HashMap<>();
int maxNumOfLinks;
int highestNodeIndex = 0;
ArrayList<Circuit> globalCircuits = new ArrayList<>();
double globTotCostPrior;
double globTotCostAfter;
double percentCost;
double endResult;
//double avgCircGain = 0;
Random rand = new Random();

/****************************************************************
 * CONTROL PARAMETERS (Change these to tune circuit generation) *
 ****************************************************************/
// A time limit for how many seconds we allow the program to search for circuits for.
int timeLimit = 36000;
// After reaching out a random nr of steps between x and y steps the circuit will try to turn around.
int circuitMaxTurnLength = 6;
int circuitMinTurnLength = 1;
int circuitTurnLength;
int circuitMaxLength = 2*circuitMaxTurnLength;
int maxNrCircuits = 50000;
int circuitsUntilAddingCapacity = 10; // When x circuits have been added the ...
double percentageCircuitsAdded = 1.00;  // ... top y% will gain optimum capacity.
double percentageIgnoreTurnLength = 0.10;
double minExpectedGain = 5*10^3;
double temperature = 0.10; // Probability of making a random move.
int minimumNodesForCircuitInMode = 10; // If less nodes use a mode of transport no circuit is made.

void main() throws IOException {
    fileMan();

    if (!readTraffic("TrafficComputed.csv")){
        dijkstraNaiveCosts();
        exportTraffic("TrafficComputed.csv");
    }
    else{
        globTotCostPrior = sumNaiveCosts();
    }
    compressInModesAndCreateCircuits();

    calculateProfit();

    exportData();
}

/*
 * Gathers functions for managing files.
 * When the function is done we will have read the files
 * for the nodes, the links and the orders.
 * Then the double edges of the network will have be removed.
 */
public void fileMan() throws FileNotFoundException {
    System.out.println("*****************");
    System.out.println("STARTUP FILEMAN");
    System.out.println("****************");

    System.out.println("\nREADING NODES:");
    readNodes("node_parameters_sweref.csv");
    System.out.println("\nREADING EDGES:");
    readEdges("link_parameters.csv");
    System.out.println("\nCHECKING CONNECTEDNESS");
    countConnectedNodes(nodes);
    System.out.println("\nCOUNTING LINK MODES");
    countLinkModes();
    System.out.println("\nELIMINATING DOUBLE EDGES");
    elimDoubleEdges(nodes);
    System.out.println("\nCOUNTING DEGREES:");
    countDegrees(nodes);
    System.out.println("\nREADING ORDERS:");
    readOrders("results_allmangods_2019.csv");
}

/*
* Reads nodes from a file.
* @param fileName the name of the file to read the nodes from.
*
* The file should be a .csv file with the relevant input.
*/
public void readNodes(String fileName) throws FileNotFoundException {
    File file = new File(fileName);
    Scanner input = new Scanner(file);
    input.nextLine();
    int objectID;
    int ID_Country;
    double X_sweref;
    double Y_sweref;
    Node node;
    int numNodes = 0;
    int nonSweNodes = 0;
    Position p;

    // Reads all nodes in Sweden
    while (input.hasNextLine()) {
        String line = input.nextLine();

        String[] inp = line.split(",");

        objectID = Integer.parseInt(inp[1]);
        ID_Country = Integer.parseInt(inp[6]);
        X_sweref = Double.parseDouble(inp[11]);
        Y_sweref = Double.parseDouble(inp[12]);
        p = new Position(X_sweref, Y_sweref);

        if (ID_Country == 1) {
            if (objectID > highestNodeIndex){
                highestNodeIndex = objectID;
            }
            node = new Node(objectID, p);
            nodes.put(objectID, node);
            usedNums.put(objectID, true);
            numNodes++;
        } else {
            nonSweNodes++;
        }
    }
    System.out.println("Disregarding " + nonSweNodes + " nodes due to not being in Sweden.");
    System.out.println("Successfully read: " + numNodes + " nodes");
}

/*
 * Reads edges from a file.
 * @param fileName the name of the file to read the edges from.
 *
 * The file should be a .csv file with the relevant input.
 */
public void readEdges (String fileName) throws FileNotFoundException {
    File file = new File(fileName);
    Scanner input = new Scanner(file);
    input.nextLine();
    int edgesRead = 0;

    int objectID;
    int orig;
    int dest;
    double length;
    String mode;
    Edge edge;
    // Reads all edges in Sweden
    while (input.hasNextLine()) {
        String line = input.nextLine();

        String[] inp = line.split(",");

        objectID = Integer.parseInt(inp[0]);
        orig = Integer.parseInt(inp[1]);
        dest = Integer.parseInt(inp[2]);
        length = Double.parseDouble(inp[3]);
        mode  = inp[14];

        if (usedNums.containsKey(orig) && usedNums.containsKey(dest)) {
            Node n1 = nodes.get(orig);
            Node n2 = nodes.get(dest);
            edge = new Edge(mode, n1, n2, length, objectID);
            n1.addNeighbour(edge);
            n2.addNeighbour(edge);
            edges.put(edge.getID(), edge);
            edgesRead++;
        }
    }
    System.out.println("Read " + edgesRead + " edges");
}

/*
 * Counts the degree of all read nodes and deletes nodes of degree 0.
 * Prints out how many nodes there are of each degree number.
 */
public void countDegrees(HashMap<Integer, Node> nodes) {
    HashMap<Integer, Integer> numDeg = new HashMap<>();
    ArrayList<Integer> nodesToRemove = new ArrayList<>();
    for(int key : nodes.keySet()){
        int deg = nodes.get(key).getDeg();

        // Checks if node is disconnected, removes it.
        if (deg == 0){
            nodesToRemove.add(key);
        } else if (numDeg.containsKey(deg)) {
            numDeg.put(deg, numDeg.get(deg) + 1);
        }
        else{
            numDeg.put(deg, 1);
        }
    }
    for (int key : nodesToRemove){
        nodes.remove(key);
    }

    for(int key : numDeg.keySet()){
        System.out.println("There are " + numDeg.get(key) + " nodes of degree " + key);
    }
}

/*
 * Iterates over all edges and counts up their mode.
 */
public void countLinkModes(){
    for(int key : nodes.keySet()){
        Node n = nodes.get(key);
        ArrayList<Edge> neighbours = n.getNeighbours();
        for (Edge edge : neighbours){
            if (numLinks.containsKey(edge.getMode())){
                numLinks.put(edge.getMode(), numLinks.get(edge.getMode()) + 1);
            }
            else{
                numLinks.put(edge.getMode(), 1);
            }
        }
    }
    maxNumOfLinks = 0;
    for(String key : numLinks.keySet()){
        if (numLinks.get(key) > maxNumOfLinks){maxNumOfLinks = numLinks.get(key);}
        System.out.println("There are " + numLinks.get(key)/2 + " links of mode:  " + key);
    }
}

// Runs a BFS to see if any nodes are disconnected.
public void countConnectedNodes(HashMap<Integer, Node> nodes) {
    HashMap<Integer, Boolean> visited = new HashMap<>();

    // Grab a random key
    List<Integer> keys = new ArrayList<>(nodes.keySet());
    int startKey = keys.get(rand.nextInt(keys.size()));
    Node start = nodes.get(startKey);
    Queue<Node> q = new LinkedList<>();
    q.add(start);

    Node next;
    while (!q.isEmpty()){
        Node v = q.poll();
        visited.put(v.getId(), true);
        ArrayList<Edge> neighbours = v.getNeighbours();
        ArrayList<HyperEdge> hypeNeighbours = v.getHypeNeighbours();
        for (Edge e : neighbours){
            Node v1 = e.getV1();
            Node v2 = e.getV2();
            if (v.getId() == v1.getId()){
                next = v2;
            }
            else{
                next = v1;
            }

            if (!visited.containsKey(next.getId())){
                visited.put(next.getId(), true);
                q.add(next);
            }
        }
        for (HyperEdge h : hypeNeighbours){
            Node v1 = h.getStart();
            Node v2 = h.getEnd();
            if (v.equals(v1)){
                next = v2;
            }
            else if (v.equals(v2)){
                next = v1;
            }
            else{
                System.out.println("ERROR: Node " + v.getId() + " has edge not connected to itself.");
                ArrayList<Edge> wrongPath = h.getEdges();
                System.out.println("Start: " + h.getStart().getId() + " End: " + h.getEnd().getId());
                for (Edge e : wrongPath){
                    System.out.println(e.getV1().getId() + " " + e.getV2().getId());
                }
                next = null;
            }

            if (next != null && !visited.containsKey(next.getId())){
                visited.put(next.getId(), true);
                q.add(next);
            }
        }
    }
    if (nodes.size() != visited.size()){
        System.out.println("WARNING: Disconnected nodes");
        System.out.println("There are " + nodes.size() + " nodes.");
        System.out.println("Of them " + visited.size() + " are connected to node " + startKey);
        System.out.println("Not removing disconnected nodes to keep all components.");
        ArrayList<Integer> removals = new ArrayList<>();
        for (int key: nodes.keySet()){
            if (!visited.containsKey(key)){
                removals.add(key);
            }
        }
        // This has been disabled so that we can run the network on multiple components.
        /*
        System.out.println("Removing disconnected nodes:");
        for (int key: removals){
            System.out.println(key);
            nodes.remove(key);
        }
        */
    }
}

/*
 * Finds and eliminates double edges.
 */
public void elimDoubleEdges(HashMap<Integer, Node> nodes) {
    Node n;
    int doubleEdges = 0;

    for (int key : nodes.keySet()){
        n = nodes.get(key);
        ArrayList<Edge> removals = new ArrayList<>();

        for (Edge e1 : n.getNeighbours()){
            for (Edge e2 : n.getNeighbours()){
                // Iterate over all pairs of edges.
                // If they are double remove the one with higher length.
                if (e1.equalLink(e2)){
                    if (!e1.equals(e2)){
                        // We now know we have a double edge.
                        if (e1.getLength() > e2.getLength()){
                            removals.add(e1);
                        }
                        if (e2.getLength() > e1.getLength()){
                            removals.add(e2);
                        }
                        // If they are the same length, remove the higher id
                        if (e1.getLength() == e2.getLength()){
                            if (e1.getID() > e2.getID()){
                                removals.add(e1);
                            }
                            else{
                                removals.add(e2);
                            }
                        }
                    }
                }
            }
        }

        for(Edge e : removals){
            if (n.getNeighbours().contains(e)){
                n.removeNeighbour(e);
                doubleEdges++;
            }
        }
    }
    if (doubleEdges > 0){
        System.out.println("WARNING: Double edges!");
        System.out.println("Removed " +  doubleEdges + " edges.");
    }
    else{
        System.out.println("No double edges detected.");
    }
}

/*
 * Reads and stores orders for later.
 */
public void readOrders(String fileName) throws FileNotFoundException {
    File file = new File(fileName);
    Scanner input = new Scanner(file);
    input.nextLine();

    int orig;
    int dest;
    double tonnage;

    while (input.hasNextLine()) {
        String line = input.nextLine();
        String[] inp = line.split(",");
        orig = Integer.parseInt(inp[0]);
        dest = Integer.parseInt(inp[1]);
        tonnage = Double.parseDouble(inp[3]);
        Order o =  new Order(orig, dest, tonnage);
        if(orderLists.containsKey(orig)){
            orderLists.get(orig).add(o);
        }
        else{
            ArrayList<Order> list = new ArrayList<>();
            list.add(o);
            orderLists.put(orig, list);
        }
    }

    int size = 0;
    for (int nodeId : orderLists.keySet()){
        ArrayList<Order> l = orderLists.get(nodeId);
        size += l.size();
    }
    System.out.println("Read " + size + " orders.");
}

public boolean readTraffic(String fileName) throws FileNotFoundException {
    System.out.println("\n*****************");
    System.out.println("READING TRAFFIC");
    System.out.println("****************");

    File file = new File(fileName);
    if (file.exists()){
        Scanner input = new Scanner(file);
        int id;
        int orig;
        int dest;
        Node origNode;
        Node destNode;
        double traffic12;
        double traffic21;
        Edge e;
        while (input.hasNextLine()){
            String line = input.nextLine();
            String[] inp = line.split(",");
            id  = Integer.parseInt(inp[0].trim());
            orig = Integer.parseInt(inp[1].trim());
            dest = Integer.parseInt(inp[2].trim());
            origNode = nodes.get(orig);
            destNode = nodes.get(dest);
            if (origNode == null){
                System.out.println("Warning: Node with id " + orig + " can't be found.");
            }
            if (destNode == null){
                System.out.println("Warning: Node with id " + dest + " can't be found.");
                for (int k : nodes.keySet()){
                    System.out.println(k);
                }
            }
            traffic12 = Double.parseDouble(inp[3].trim());
            traffic21 = Double.parseDouble(inp[4].trim());
            e = edges.get(id);
            // Tries to add the traffic to both nodes.
            if (!addTrafficToEdge(e, traffic12, origNode, destNode) || !addTrafficToEdge(e, traffic21, origNode, destNode)){
                System.out.println("Error occurred at line: " + id);
            }

        }
        return true;
    }
    else{
        System.out.println("File not found, computing.");
        return false;
    }
}

public void exportTraffic(String fileName) throws IOException {
    System.out.println("\n*****************");
    System.out.println("EXPORTING TRAFFIC");
    System.out.println("****************");
    File f = new File(fileName);
    f.createNewFile();
    FileWriter fileWriter = new FileWriter(fileName);
    PrintWriter printWriter = new PrintWriter(fileWriter);
    for (Edge e: edges.values()){
        printWriter.println(e.getID() + ", " + e.getV1().getId() + ", " + e.getV2().getId() + ", " + e.getTraffic12() + ", " + e.getTraffic21());
    }
    printWriter.flush();
    printWriter.close();
}
/*
 * Runs Dijkstra figuring out the shortest path and storing it
 * as recursive instructions that can reconstruct the path in the
 * Nodes' dijkstraPrevs (but wipes this after a run to save memory)
 * Then computes the naive total cost.
 *
 * Note: This could have been done using Floyd-Warshall
 * but due to most graphs being rather sparse running Dijkstra from
 * each node should be more time efficient.
 */
public void dijkstraNaiveCosts(){
    System.out.println("\n*****************");
    System.out.println("RUNNING DIJKSTRA");
    System.out.println("****************");

    int i = 0;
    long tic = System.currentTimeMillis();
    for (int key: nodes.keySet()){
        long toc = System.currentTimeMillis();
        int eta = (int) ((toc - tic) * ((nodes.size() - i) /(double) (1000*i) ));
        System.out.print("Nodes managed: " + i + "/" + nodes.size() + " in " + ((toc-tic)/1000) + "s. " + "Left: " + eta + "s.\r");
        i++;
        Node n = nodes.get(key);
        n.dijkstra(highestNodeIndex);
        manageOrders(n);
        // This should hopefully save memory if the garbage collector works.
        n.dijkstraReset();
    }
    globTotCostPrior = sumNaiveCosts();
}

/*
 * Used as a subroutine for dijkstraNaiveCosts()
 * Adds all goods sent from one node into the network along the shortest path from the point.
 */
public void manageOrders(Node n){
    if (orderLists.containsKey(n.getId())){
        ArrayList<Order>  l = orderLists.get(n.getId());
        for (Order o : l){
            // Skips orders outside Sweden.
            if (!nodes.containsKey(o.getOrig())){continue;}
            if (!nodes.containsKey(o.getDest())){continue;}
            // Finds orders with the right id.
            if (o.getOrig() == n.getId()){
                // Adds the tonnage to all edges on the shortest path.
                ArrayList<Node> path = n.pathToNode(nodes.get(o.getDest()));
                if (path == null){
                    System.out.println("Error: No path found from Dijkstra. Disregarding order from:" + o.getOrig() + " to " + o.getDest() + " with tonnage " + o.getTonnage());
                }
                else{
                    for (int i = 0; i < path.size()-1; i++){
                        Node v1 = path.get(i);
                        Node v2 = path.get(i+1);

                        // Add the traffic in the correct direction.
                        for (Edge e : v1.getNeighbours()){
                            if (e.getOtherNode(v1).equals(v2)){
                                addTrafficToEdge(e, o.getTonnage(), v1, v2);
                            }
                        }
                    }
                }
            }
        }
    }
}

public boolean addTrafficToEdge(Edge e, double tonnage, Node v1, Node v2) {
    boolean success = true;
    try{
        e.addTraffic(tonnage, v1, v2);
    }
    catch (WrongNodeForTrafficException err){
        System.out.println("Could not add traffic for edge from " + e.getV1().getId() + " to " + e.getV2().getId());
        System.out.println("Nodes given: " + v1.getId() + " and " + v2.getId());
        success = false;
    }
    catch (NegativeTrafficException err) {
        System.out.println("Could not add traffic " + tonnage + " to edge:" + e.getV1().getId() + " to " + e.getV2().getId());
        System.out.println("With traffic v1->v2: " + e.getTraffic12() + " v2->v1: " + e.getTraffic21());
        System.out.println("Direction attempted to add: " + v1.getId() + " and " + v2.getId());
        success = false;
    }
    return success;
}
/*
 * Computes the naive total cost.
 */
public double sumNaiveCosts(){
    double globTotCost = 0;
    for (Edge e: edges.values()){
        globTotCost += e.getCost();
    }
    globTotCost *= 2;
    System.out.println("Naive total cost: " + globTotCost);
    return globTotCost;
}

/*
 * Sums the length of the path.
 */
/*public double sumPathLen(ArrayList<Edge> path){
    double s = 0;
    for (Edge e: path){
        s += e.getLength();
    }
    return s;
}*/


/*
 * Creates a compressed version for each mode of transportation and then runs createCircuits on it.
 */
private void compressInModesAndCreateCircuits(){
    for (String mode : numLinks.keySet()){
        System.out.println("\n\n\n*****************");
        System.out.println("Processing mode: " + mode);
        System.out.println("*****************");
        compressController(mode);

        int localTimeLimit = timeLimit;
        // If less than 1/10th of the links are in a mode, spend 1/10 of the max time on it.
        if (numLinks.get(mode) <  maxNumOfLinks*0.1){
            localTimeLimit *= 0.1;
        }
        // If less than 1/100th it spends 1/100th of the mx time on it.
        if (numLinks.get(mode) <  maxNumOfLinks*0.01){
            localTimeLimit *= 0.1;
        }
        // If there are too few nodes in the compressed network do nothing.
        if (compressedNodes.size() > minimumNodesForCircuitInMode){
            createCircuits(localTimeLimit);
        }
    }
}

/*
 * Compresses the network
 * @param mode: A string corresponding to the mode of transportation.
 */
private void compressController(String mode){
    System.out.println("\n*****************");
    System.out.println("COMPRESSING NETWORK");
    System.out.println("****************");
    ArrayList<Circuit> circuits = new ArrayList<>();
    compressedNodes = new HashMap<>();

    // Copies over nodes so we can manipulate edges and hyperedges without ruining the original network.
    for (int key : nodes.keySet()){
        Node n = nodes.get(key);
        compressedNodes.put(key,n.clone());
    }
    // Needs to copy edges as well so that the edges in the copressed network
    // actually go between the nodes of the compressed network.
    compressEdges(mode);
    elimDoubleEdges(compressedNodes);

    // Repeatedly compress nodes until none remain to be compressed.
    boolean cont;
    do{
        cont = compressNetwork(circuits);
    }while(cont);
    System.out.println("Implicit circuits found during compression: " + circuits.size());

    System.out.println("Nodes after compression: " + compressedNodes.size());

    if (!compressedNodes.isEmpty()){
        countDegrees(compressedNodes);
        countConnectedNodes(compressedNodes);
    }

    // Grab implicit circuits created from the compression.
    grabImplicitCircuits(compressedNodes, circuits);
    verifyValueOfImplicitCircuits(circuits);
}

/*
 * Compresses the network. Finds implicit circuits (that is, circuits created by compression).
 * @param: circuits: A list of circuits to place any implicit circuits found in.
 *
 * return: A boolean which is true iff changes were made to the network.
 */
private boolean compressNetwork(ArrayList<Circuit> circuits){
    boolean compressedAnything = false;
    ArrayList<Integer> removals;

    // Removing vertices of degree 0.
    removals = new ArrayList<>();
    for (int key : compressedNodes.keySet()){
        Node n = compressedNodes.get(key);
        if (n.getDeg() == 0){
            removals.add(key);
        }
    }
    for (int key : removals){
        compressedNodes.remove(key);
    }


    // Removing vertices of degree 1, with possibility of this creating more, so repeat.

    do{
        removals = new ArrayList<>();
        for  (int key : compressedNodes.keySet()){
            Node n = compressedNodes.get(key);
            if (n.getDeg() == 1){
                removals.add(key);
                n.removeDeg1();
            }
        }
        grabImplicitCircuits(removals, compressedNodes, circuits);
        for (Integer key : removals){
            compressedAnything = true;
            compressedNodes.remove(key);
        }
    } while (!removals.isEmpty());


    // Compressing vertices of degree 2
    removals = new ArrayList<>();

    for  (int key : compressedNodes.keySet()){
        Node n = compressedNodes.get(key);
        if (n.getDeg() == 2){
            removals.add(key);
            n.compress();
        }
    }
    grabImplicitCircuits(removals, compressedNodes, circuits);
    for (Integer key : removals){
        compressedAnything = true;
        compressedNodes.remove(key);
    }
    return compressedAnything;
}

// Copies the edges into the compressed network
public void compressEdges(String mode){
    for (Edge e: edges.values()){
        // Only add edges of the mode we're currently working with.
        if (e.getMode().equals(mode)){
            // Gets v1 in the compressed nodes instead of the normal.
            Node v1 = compressedNodes.get(e.getV1().getId());
            Node v2 = compressedNodes.get(e.getV2().getId());
            Edge newE = e.edgeCopy(v1, v2);
            compressedEdges.put(newE.getID(), newE);
            v1.addNeighbour(newE);
            v2.addNeighbour(newE);
        }
    }
}

/*
 * Creates circuits in the current compressed network.
 * @param localTimeLimit: The time limit for how long circuits are generated for.
 */
public void createCircuits(int localTimeLimit){
    System.out.println("\n*****************");
    System.out.println("CREATING CIRCUITS");
    System.out.println("****************");
    long tic = System.currentTimeMillis();
    long toc;
    long timeElapsed;
    int batches = 0;
    ArrayList<Circuit> tempCircuits = new ArrayList<>();
    do{
        toc = System.currentTimeMillis();
        timeElapsed = (toc - tic)/1000;
        System.out.print("Circuits made: " + globalCircuits.size() + " Current Potential Circuits: " + tempCircuits.size() + " Batches made: " + batches + " Time Elapsed: " + timeElapsed + " / " + localTimeLimit + "\r");
        Circuit c = makeRandCircuit();
        if (c != null){
            if (circuitQualityAssurance(c, tempCircuits)){
                tempCircuits.add(c);
            }
        }
        // If enough circuits have been generated adding the good ones.
        if (tempCircuits.size() >= circuitsUntilAddingCapacity){
            batches++;

            tempCircuits.sort(Comparator.reverseOrder());
            addCircuitsToGlobal(tempCircuits);
            // Empty the list, discarding the underperforming circuits.
            tempCircuits = new ArrayList<>();
            // Can easily add average circuit gain as a bar to include a circuit.
            //updateAvgCircGain();
        }
    } while(timeElapsed < localTimeLimit && globalCircuits.size() < maxNrCircuits);
}

/*
 * Places the circuits in the global list.
 */
public void addCircuitsToGlobal(ArrayList<Circuit> tempCircuits){
    double totValue = 0;
    for (int i = 0; i < circuitsUntilAddingCapacity*percentageCircuitsAdded; i++){
        Circuit cToAdd = tempCircuits.get(i);
        // Verify if it's still worthwhile to add the circuit.
        double eg = cToAdd.expectedGain();
        totValue += eg;
        //System.out.println("Expected Gain of adding circuit: " + eg);
        if (eg > 0){
            // Assign updated cost in the compressed network
            cToAdd.assignOptimumCapacity();
            // Create copy in the non-compressed network
            Circuit nonCompressedC = uncompress(cToAdd);
            // Assign it's capacity update on the normal network.
            nonCompressedC.assignOptimumCapacity();
            globalCircuits.add(nonCompressedC);
        }
    }
    System.out.println("Capacity Reached. Batch had value: " + totValue);
}

/*
 * Takes a circuit in the compressed network and creates a new version of the circuit in the noncompressed network.
 * @param c: A circuit in the compressed network.
 */
public Circuit uncompress(Circuit c){
    ArrayList<Edge> circuitEdges = c.getEdges();
    ArrayList<Edge> nonCompressedEdges = new ArrayList<>();
    for (Edge e : circuitEdges){
        // Find all edges equivalent in the non-compressed network.
        nonCompressedEdges.add(edges.get(e.getID()));
    }
    Node nonCompressedStart = nodes.get(c.getStart().getId()); // The corresponding node in the non-compressed
    Circuit nonCompressedC = new Circuit(nonCompressedStart, nonCompressedEdges);
    return nonCompressedC;
}

/*
 * Finds all implicit circuits in all nodes and adds them to the list of circuits.
 */
public void grabImplicitCircuits(HashMap<Integer, Node> nodes, ArrayList<Circuit> circuits){
    for (Node n : nodes.values()){
        circuits.addAll(n.getImplicitCircuits());
    }
}

/*
 * Finds all implicit circuits in all nodes and adds them to the list of circuits.
 */
public ArrayList<Circuit> grabImplicitCircuits(ArrayList<Integer> nodeIndices, HashMap<Integer, Node> nodes,
                                               ArrayList<Circuit> circuits){
    for (int i : nodeIndices){
        Node n = nodes.get(i);
        for (Circuit c : n.getImplicitCircuits()){
            circuits.add(c);
        }
    }
    return circuits;
}

/*
 * Adds the sufficiently good implicit circuits to the global network of circuits.
 */
public void verifyValueOfImplicitCircuits(ArrayList<Circuit> circuits){
    ArrayList<Circuit> removals = new ArrayList<>();
    for (Circuit c : circuits){
        // Verify if it's still worthwhile to keep the circuit.
        double eg = c.expectedGain();
        //System.out.println("Expected Gain of adding implicit circuit: " + eg);
        if (eg > 0){
            //System.out.println("Adding circuit: ");
            c.assignOptimumCapacity();
            Circuit newC = uncompress(c);
            newC.assignOptimumCapacity();
            globalCircuits.add(newC);
            //System.out.println("Capacity: " + c.getCapacity());
            //System.out.println("Circuit had value: " + c.getGain());
        }
    }
}

/*
 * Creates a new circuit based off of the parameters at the start of the document based on the heuristic.
 */
public Circuit makeRandCircuit(){
    // Choose starting node.
    // Make the keyset into an array, pick a random node to start.
    Object[] keys = compressedNodes.keySet().toArray();
    int key = (int) keys[rand.nextInt(keys.length)];
    Node start = compressedNodes.get(key);

    // Choose a random turnlength
    circuitTurnLength = rand.nextInt(circuitMinTurnLength,circuitMaxTurnLength+1);

    ArrayList<Edge> edges = new ArrayList<>();
    ArrayList<HyperEdge> hyperEdges = new ArrayList<>();
    ArrayList<Node> visited = new ArrayList<>();
    // Note: We don't add visited to start so we can find it again.

    Node cur = pickNextNode(start, start, edges, hyperEdges, visited);
    if (cur == null){
        return null;
    }
    while (!cur.equals(start)){
        visited.add(cur);
        cur = pickNextNode(cur, start, edges, hyperEdges, visited);
        if (cur == null){
            return null;
        }

        // Control that we haven't made something too long.
        if (edgesUsed(edges, hyperEdges) > circuitMaxLength){return null;}
    }

    return new Circuit(start, edges);
}

/*
 * Takes in a list of circuits and a new circuit, verifying that the new circuit is not in the
 * list of circuits and that the new circuit is good enough.
 */
public boolean circuitQualityAssurance(Circuit c, ArrayList<Circuit> tempCircuits){
    // Verify that the circuit is good enough.
    double eg = c.expectedGain();
    if (!c.allZeroFlow()){
        // Commenting out code for testing.
        /*c.printCircuit();
        //for (double d: c.getGoodsInFlow()){System.out.print(d + " ");}
        System.out.println("\nExpected Gain of adding circuit: " + eg);*/
        if (eg > minExpectedGain){
            /*System.out.println("Expected gain: " + eg);
            System.out.println("Testing for copies.");*/
            return !hasCopy(c, tempCircuits);
        }
    }
    return false;
}

/*
 * There are clever ways of doing this. I leave that to someone who wants to do further optimization.
 */
public boolean hasCopy(Circuit c, ArrayList<Circuit> tempCircuits){
    boolean copyFound = false;
    // Testing against circuits already made
    for (Circuit old : globalCircuits){
        if (old.equals(c)){
            copyFound = true;
        }
    }

    // Testing against the potential circuits.
    for (Circuit temp : tempCircuits){
        if (temp.equals(c)){
            copyFound = true;
        }
    }
    if (!copyFound){
        //System.out.println("Passed!");
    }

    return copyFound;
}

// Compute how many extra edges have been added by using hyperedges.
// I.e, we count the hyperedges as single edges despite adding multiple to the circuit.
public int edgesUsed(ArrayList<Edge> edges, ArrayList<HyperEdge> hyperEdges){
    int lenOfHyperEdges = 0;
    if (!hyperEdges.isEmpty()){
        for (HyperEdge e : hyperEdges){
            lenOfHyperEdges += e.getEdges().size() - 1;
        }
    }
    return edges.size() - lenOfHyperEdges;
}

/*
 * Picks the next node for the random circuit according to the heuristic.
 */
public Node pickNextNode(Node v, Node start, ArrayList<Edge> circEdges,
                         ArrayList<HyperEdge> hypeEdges, ArrayList<Node> visited){
    ArrayList<Edge> options;
    ArrayList<HyperEdge> hypeOptions;

    options = v.getNeighbours();
    removePreviouslyUsed(v, options, circEdges, visited);
    hypeOptions = v.getHypeNeighbours();
    removePreviouslyUsedHype(v, hypeOptions, hypeEdges, visited);

    // If all options are exhausted we quit.
    if (options.isEmpty() && hypeOptions.isEmpty()){
        return null;
    }

    // Probability of ignoring the turn length:
    if (rand.nextDouble() > percentageIgnoreTurnLength){
        // Limits options if above circuitTurnLength.
        if (edgesUsed(circEdges, hypeOptions) > circuitTurnLength){
            controlDirection(v,start, options, hypeOptions);
        }
    }

    // Probability of making a random move
    if (rand.nextDouble() < temperature){
        Node nextNodeChosen;
        int choice = rand.nextInt(hypeOptions.size() + options.size());
        if (choice >= options.size()){
            choice -= options.size();
            HyperEdge e = hypeOptions.get(choice);
            addEdgesFromHyperEdge(e, circEdges, v);
            hypeEdges.add(e);
            nextNodeChosen = e.getOtherNode(v);
        }
        else{
            Edge e = options.get(choice);
            circEdges.add(e);
            nextNodeChosen = e.getOtherNode(v);
        }
        return nextNodeChosen;
    }
    // Pick the next node based on which edge or hyperEdge has the biggest directional difference.
    Edge bestEdge = pickBestEdge(v, options);
    HyperEdge bestHyperEdge = pickBestHyperEdge(v, hypeOptions);

    if (bestEdge == null){
        addEdgesFromHyperEdge(bestHyperEdge, circEdges, v);
        hypeEdges.add(bestHyperEdge);
        return bestHyperEdge.getOtherNode(v);
    }
    else if (bestHyperEdge == null){
        circEdges.add(bestEdge);
        return bestEdge.getOtherNode(v);
    }
    // Both are non-null, pick the best one.
    else{
        if (bestEdge.getOutgoingTrafficDiff(v) > bestHyperEdge.getAverageOutgoingTrafficDiff(v)){
            circEdges.add(bestEdge);
            return bestEdge.getOtherNode(v);
        }
        else{
            addEdgesFromHyperEdge(bestHyperEdge, circEdges, v);
            hypeEdges.add(bestHyperEdge);
            return bestHyperEdge.getOtherNode(v);
        }
    }
}

/*
 * Removes previously used edges so that no circuit goes backwards along an edge it's already been on.
 */
public void removePreviouslyUsed(Node v, ArrayList<Edge> options, ArrayList<Edge> circEdges,
                                 ArrayList<Node> visited){
    ArrayList<Edge> removals = new ArrayList<>();
    for (Edge e : options){
        // No repeat edges
        if (circEdges.contains(e)){
            removals.add(e);
        }
        // No repeat nodes
        if(visited.contains(e.getOtherNode(v))){
            removals.add(e);
        }
    }
    for (Edge e : removals){
        options.remove(e);
    }
}

/*
 * As removePreviouslyUsed but for hyperedges.
 */
public void removePreviouslyUsedHype(Node v, ArrayList<HyperEdge> options, ArrayList<HyperEdge> hypeEdges,
                                 ArrayList<Node> visited){
    ArrayList<HyperEdge> removals = new ArrayList<>();
    for (HyperEdge e : options){
        // No repeat edges
        if (hypeEdges.contains(e)){
            removals.add(e);
        }
        // No repeat nodes
        if(visited.contains(e.getOtherNode(v))){
            removals.add(e);
        }
    }
    for (HyperEdge e : removals){
        options.remove(e);
    }
}

/*
 * If there exists an option which moves closer to the origin it removes all that don't.
 */
public void controlDirection(Node v, Node start, ArrayList<Edge> options,
                             ArrayList<HyperEdge> hypeOptions){
    // First we verify the existence of an edge in the right direction.
    boolean closerExists = false;
    double distFromV;
    double dist;
    distFromV = v.getPos().distance(start.getPos());
    ArrayList<Edge> removals = new ArrayList<>();
    ArrayList<HyperEdge> hypeRemovals = new ArrayList<>();

    for  (Edge e : options){
        Node v2 = e.getOtherNode(v);
        dist = v2.getPos().distance(start.getPos());
        if (dist < distFromV){
            closerExists = true;
        }
        else{
            removals.add(e);
        }
    }
    for (HyperEdge e : hypeOptions){
        Node v2 = e.getOtherNode(v);
        dist = v2.getPos().distance(start.getPos());
        if (dist < distFromV){
            closerExists = true;
        }
        else{
            hypeRemovals.add(e);
        }
    }
    // If a closer option exists remove all that aren't.
    if (closerExists){
        for (Edge e : removals){
            options.remove(e);
        }
        for(HyperEdge e : hypeRemovals){
            hypeOptions.remove(e);
        }
    }
}

public Edge pickBestEdge(Node v, ArrayList<Edge> options){
    if (options.isEmpty()){
        return null;
    }
    double bestOutgoing = options.getFirst().getOutgoingTrafficDiff(v);
    Edge bestEdge = options.getFirst();
    for (Edge e : options){
        if (e.getOutgoingTrafficDiff(v) > bestOutgoing){
            bestOutgoing = e.getOutgoingTrafficDiff(v);
            bestEdge = e;
        }
    }
    return bestEdge;
}

public HyperEdge pickBestHyperEdge(Node v, ArrayList<HyperEdge> hypeOptions){
    if (hypeOptions.isEmpty()){
        return null;
    }
    // TODO: The choice to use the average is somewhat arbitrary, but maybe reasonable?
    double bestOutgoing = hypeOptions.getFirst().getAverageOutgoingTrafficDiff(v);
    HyperEdge bestEdge = hypeOptions.getFirst();
    for (HyperEdge e : hypeOptions){
        if (e.getAverageOutgoingTrafficDiff(v) > bestOutgoing){
            bestOutgoing = e.getAverageOutgoingTrafficDiff(v);
            bestEdge = e;
        }
    }
    return bestEdge;
}

// Adds the edges in the correct direction so the circuit can be reconstructed later.
public void addEdgesFromHyperEdge(HyperEdge bestHyperEdge, ArrayList<Edge> circEdges, Node v){
    if (v.equals(bestHyperEdge.getStart())){
        for (Edge e : bestHyperEdge.getEdges()){
            circEdges.add(e);
        }
    }
    // We're coming from the wrong direction and need to add the edges in reverse.
    else if (v.equals(bestHyperEdge.getEnd())){
        ArrayList<Edge> hypeEdges = bestHyperEdge.getEdges();
        for (int i = hypeEdges.size() - 1; i >= 0; i--){
            circEdges.add(hypeEdges.get(i));
        }
    }
    else{
        System.out.println("ERROR: Hyperedge doesn't have v as start/end node.");
    }

}

/*public void updateAvgCircGain(){
    double sum = 0;
    for (Circuit c: circuits){
        sum += c.getGain();
    }
    avgCircGain = sum/circuits.size();
}*/

public void calculateProfit(){
    System.out.println("\n*****************");
    System.out.println("CALCULATING PROFITS");
    System.out.println("****************");

    double circGain = 0;
    for (Circuit c : globalCircuits){
        circGain += c.getGain();
        //System.out.println("Improvement: " + c.getGain());
    }
    System.out.println("CircGain: " + circGain);
    endResult = globTotCostPrior - circGain;

    System.out.println("Naive total cost: " + globTotCostPrior);
    System.out.println("Cost after circuits: " + endResult);

    System.out.println("RECOUNT (Should be same as cost after circuits): ");
    double circSum = 0;
    for (Circuit c : globalCircuits){
        circSum += c.circuitCost();
    }
    globTotCostAfter = sumNaiveCosts();
    double trueGain = globTotCostPrior - (globTotCostAfter + circSum);
    percentCost = globTotCostAfter /globTotCostPrior;
    System.out.println("Total cost of circuits: " + circSum);
    System.out.println("Total cost after changes, circuit included: " + (globTotCostAfter + circSum));
    System.out.println("Gain from circuits: " + trueGain);
    System.out.printf("Percentual cost after circuits are added: %.1f%%\n", percentCost*100);
    System.out.println("Ratio with circGain (should be exactly 1 down to rounding errors if nothing weird has happened): " + (trueGain/circGain));
}

/*
 * Writes the circuits created in order of how good they're expected to be.
 */
public void exportData() throws IOException {
    System.out.println("\n*****************");
    System.out.println("EXPORTING DATA");
    System.out.println("****************");

    File f = new File("Circuits.csv");
    f.createNewFile();
    FileWriter fileWriter = new FileWriter("Circuits.csv");
    PrintWriter printWriter = new PrintWriter(fileWriter);
    double circGain = globTotCostPrior - endResult;
    printWriter.println("Capacity, Circuit gain: " + circGain + " Naive total prior: " + globTotCostPrior + " Fraction of  cost after including circuits: " + percentCost);
    for (Circuit c : globalCircuits){
        c.printCircuit(printWriter, false);
    }
    printWriter.flush();
    printWriter.close();

    // Edges, not counting the circuits.
    File f2 = new File("LinkOutput.csv");
    f2.createNewFile();
    FileWriter fileWriter2 = new FileWriter("LinkOutput.csv");
    PrintWriter printWriter2 = new PrintWriter(fileWriter2);
    printWriter2.println("A,B,Tonnage,Mode");
    for (Edge e: edges.values()){
        Node v1 = e.getV1();
        Node v2 = e.getV2();
        printWriter2.printf("%d, %d, %f, %s\n", v1.getId(), v2.getId(), e.getTotalTraffic(), e.getMode());
    }
    printWriter2.flush();
    printWriter2.close();

    // Circuits
    File f3 = new File("CircuitsWithResults.csv");
    f3.createNewFile();
    FileWriter fileWriter3 = new FileWriter("CircuitsWithResults.csv");
    PrintWriter printWriter3 = new PrintWriter(fileWriter3);
    circGain = globTotCostPrior - endResult;
    printWriter.println("Columns, Circuit gain: " + circGain + " Naive total prior: " + globTotCostPrior + " Fraction of  cost after including circuits: " + percentCost);
    for (Circuit c : globalCircuits){
        c.printCircuit(printWriter3, true);
    }
    printWriter.flush();
    printWriter.close();

    System.out.println("Successfully exported data!");
}