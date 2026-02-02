import java.util.ArrayList;

// This class describes edges for the compressed network.
public class HyperEdge{
    private Node start;
    private Node end;

    private final ArrayList<Edge> edges;

    public HyperEdge(Node start, Node end, Edge e1, Edge e2){
        edges = new ArrayList<>();
        this.start = start;
        this.end = end;

        if (e1.getV1().equals(start) || e1.getV2().equals(start)){
            edges.add(e1);
            edges.add(e2);
        }
        else if (e2.getV1().equals(start) || e2.getV2().equals(start)){
            edges.add(e2);
            edges.add(e1);
        }
        else{
            System.out.println("ERROR: Edge does not have correct end.");
        }
    }

    public HyperEdge(Node start, Node end,  ArrayList<Edge> edges){
        this.edges = edges;
        this.start = start;
        this.end = end;

        verifyConnected();
        //TODO: Verify connectivity.
    }

    public boolean verifyConnected(){
        //TODO
        return true;
    }

    public void addEdge(Edge e){
        // Adding edge at start
        if (e.getV1().equals(start) || e.getV2().equals(start)){
            // We're changing the start, so need to remove this edge from the old start.
            start.removeHypeNeighbour(this);
            start = e.getOtherNode(start);
            edges.addFirst(e);
        }
        // Adding edge at end
        else if (e.getV1().equals(end) || e.getV2().equals(end)){
            // We're changing the end, so need to remove this edge from the old end.
            end.removeHypeNeighbour(this);
            end = e.getOtherNode(end);
            edges.addLast(e);
        }
    }

    public HyperEdge merge(HyperEdge e){
        Node common = null;
        Node newStart = null;
        Node newEnd = null;
        ArrayList<Edge> otherEdges = e.getEdges();
        ArrayList<Edge> mergedEdges = new ArrayList<>();

        if (e.getStart().equals(start)){
            common = start;
            newStart = end;
            newEnd = e.getEnd();
            // We read this in reverse, then e.
            //  this    e
            //  <----.---->
            for (int i = edges.size() - 1; i >= 0; i--){
                mergedEdges.add(edges.get(i));
            }
            for (int i = 0; i < otherEdges.size(); i++){
                mergedEdges.add(otherEdges.get(i));
            }
        }
        else if (e.getEnd().equals(start)){
            common = start;
            newStart = e.getStart();
            newEnd = end;
            // Good case, just read edges from e then this.
            //  this    e
            //  <----.<----
            for (int i = 0; i < otherEdges.size(); i++){
                mergedEdges.add(otherEdges.get(i));
            }
            for (int i = 0; i < edges.size(); i++){
                mergedEdges.add(edges.get(i));
            }
        }
        else if (e.getStart().equals(end)){
            common = end;
            newStart = start;
            newEnd = e.getEnd();
            // Good case, read edges from this, then e.
            //  this    e
            //  ---->.---->
            for (int i = 0; i < edges.size(); i++){
                mergedEdges.add(edges.get(i));
            }
            for (int i = 0; i < otherEdges.size(); i++){
                mergedEdges.add(otherEdges.get(i));
            }
        }
        else if (e.getEnd().equals(end)){
            common = end;
            newStart = start;
            newEnd = e.getStart();
            // We read one, then e in reverse
            //  this    e
            //  ---->.<----
            for (int i = 0; i < edges.size(); i++){
                mergedEdges.add(edges.get(i));
            }
            for (int i = otherEdges.size() - 1; i >= 0; i--){
                mergedEdges.add(otherEdges.get(i));
            }
        }
        else{
            System.out.println("Error: Tried merging two hyperEdges with no start/end in common.");
        }

        return new HyperEdge(newStart, newEnd, mergedEdges);
    }

    public Circuit toCircuit(){
        if (!start.equals(end))
        {
            throw new RuntimeException("ERROR: tried to make circuit from hyperEdge with diffrent start/end");
        }
        else{
            // Need to create a copy of the edges ArrayList as it can be modified later which ruins the circuit.
            ArrayList<Edge> circEdges = new ArrayList<>();
            for (Edge e : edges){
                circEdges.add(e);
            }
            return new Circuit(start, circEdges);
        }
    }

    public Node getStart(){return start;}
    public Node getEnd(){return end;}

    public Node getOtherNode(Node v) {
        if(v.equals(start)){return end;}
        else if (v.equals(end)){return start;}
        else{
            System.out.println("ERROR: Get other node fed node not in edge.");
            return null;
        }
    }

    public ArrayList<Edge> getEdges(){
        ArrayList<Edge> l = new ArrayList<>();
        for (Edge e : edges){
            l.add(e);
        }
        return l;
    }

    public double getAverageOutgoingTrafficDiff(Node v){
        double sum = 0;
        if (v.equals(start)){
            // Edges are ordered from start to finish.
            Node v1 = start;
            for (Edge e : edges){
                sum += e.getOutgoingTrafficDiff(v1);
                v1 = e.getOtherNode(v1);
            }
            return sum/ edges.size();
        }
        else if (v.equals(end)){
            // Edges are ordered from start to finish.
            // We add them up in the opposite direction
            // by swapping node before adding to the sum.
            Node v1 = start;
            for (Edge e : edges){
                v1 = e.getOtherNode(v1);
                sum += e.getOutgoingTrafficDiff(v1);
            }
            return sum/ edges.size();
        }
        else {
            System.out.println("ERROR: getAverageOutgoingTrafficDiff() got node not on start/end.");
            return 0;
        }
    }
}
