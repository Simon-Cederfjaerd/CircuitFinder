// Contains a node and a cost for usage in Dijkstra.
// The datastructure will return from Node v1 that the path there has length x and it's previous node is v2.
public class NodeCost implements Comparable<NodeCost> {
    private Node dest;
    private Node orig;
    private double length;

    public NodeCost(Node dest, Node orig, double len){
        this.dest = dest;
        this.orig = orig;
        length = len;
    }

    public Node getDest(){return dest;}
    public Node getOrig(){return orig;}
    public double getLength(){return length;}

    @Override
    public int compareTo(NodeCost nc) {
        return Double.compare(this.length, nc.getLength());
    }
}
