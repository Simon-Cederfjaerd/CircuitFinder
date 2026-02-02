import java.util.ArrayList;
import java.util.PriorityQueue;
import java.util.HashSet;

public class Node {
    private final ArrayList<Edge> neighbours;
    private final ArrayList<HyperEdge> hypeNeighbours;
    private final ArrayList<Circuit> implicitCircuits;
    private final int id;
    private NodeCost[] dijkstraPrevs;
    private final Position pos;

    public Node (int id, Position p){
        this.id = id;
        neighbours = new ArrayList<>();
        hypeNeighbours = new ArrayList<>();
        implicitCircuits = new ArrayList<>();
        pos = p;
    }

    /*
     * Only works on nodes of degree 2!
     */
    public void compress(){
        if (getDeg() != 2){
            System.out.println("TRIED COMPRESSING NON-2-DEG");
            return;
        }
        if (!hypeNeighbours.isEmpty()){
            HyperEdge h1 = hypeNeighbours.getFirst();
            compress(h1);
        }
        else{
            Edge e1 = neighbours.get(0);
            Edge e2 = neighbours.get(1);
            Node v1 = e1.getOtherNode(this);
            Node v2 = e2.getOtherNode(this);
            HyperEdge h = new HyperEdge(v1, v2, e1, e2);

            // Updating neighbours of v1, v2.
            v1.removeNeighbour(e1);
            v2.removeNeighbour(e2);
            v1.addHypeNeighbour(h);
            v2.addHypeNeighbour(h);

        }
    }

    // Compression if there is already a hyperEdge for one neighbour.
    public void compress(HyperEdge h){
        if (getDeg() != 2){
            System.out.println("TRIED COMPRESSING NON-2-DEG");
            return;
        }
        // Merge two hyperEdges
        if (neighbours.isEmpty()){
            HyperEdge merged = hypeNeighbours.getFirst().merge(hypeNeighbours.getLast());
            HyperEdge h1 = hypeNeighbours.getFirst();
            HyperEdge h2 = hypeNeighbours.getLast();
            // Remove the two hyperedges from their other nodes.
            Node v1 = h1.getOtherNode(this);
            v1.removeHypeNeighbour(h1);
            Node v2 = h2.getOtherNode(this);
            v2.removeHypeNeighbour(h2);

            // Checks if a circuit has been made.
            if (merged.getStart().equals(merged.getEnd())){
                implicitCircuits.add(merged.toCircuit());
            }
            else{
                // Add the merged hyperEdge
                v1.addHypeNeighbour(merged);
                v2.addHypeNeighbour(merged);
            }

        }
        // We have only one non-hyperEdge
        else{
            Edge e = neighbours.getFirst();
            Node v = e.getOtherNode(this);
            h.addEdge(e);
            v.removeNeighbour(e);
            if (h.getStart().equals(h.getEnd())){
                implicitCircuits.add(h.toCircuit());
            }
            else{
                v.addHypeNeighbour(h);
            }
        }
    }

    /*
     * Used to remove edges to nodes of degree 1.
     */
    public void removeDeg1(){
        if (getDeg() != 1){
            System.out.println("ERROR: Tried to removeDeg1() on non-deg 1 node.");
            return;
        }
        // Removes edges to this node from all 1 neighbours.
        for (Edge e : neighbours){
            e.getOtherNode(this).removeNeighbour(e);
        }
    }

    public void dijkstra(int highestNodeIndex){
        dijkstraPrevs = new NodeCost[highestNodeIndex+1];
        HashSet<Node> completed = new HashSet<>();
        PriorityQueue<NodeCost> pq = new PriorityQueue<>();

        pq.offer(new NodeCost(this, this, 0));

        Node next;
        Node another;
        while (!pq.isEmpty()){
            NodeCost nc = pq.poll();
            next = nc.getDest();
            if (completed.contains(next)){continue;}
            completed.add(next);
            dijkstraPrevs[next.getId()] = nc;

            for (Edge e : next.neighbours){
                another = e.getOtherNode(next);
                pq.offer(new NodeCost(another, next, nc.getLength() + e.getLength()));
            }
        }
    }

    public void dijkstraReset(){
        dijkstraPrevs = null;
    }

    /*
     * Returns the shortest path to a node after Dijkstra has been run.
     */
    public ArrayList<Node>pathToNode(Node n){
        if(dijkstraPrevs[n.getId()] == null){
            return null;
        }
        ArrayList<Node> path = new ArrayList<>();
        while(!n.equals(this)){
            path.add(n);
            n = dijkstraPrevs[n.getId()].getOrig();
        }
        return path;
    }

    /*public void printDijkstra(int highestNodeIndex){
        for (int i = 0; i <= highestNodeIndex; i++){
            NodeCost nc = dijkstraPrevs[i];
            Node n = nc.getDest();
            double length = nc.getLength();
            ArrayList<Node>path = pathToNode(n);

            System.out.println("Node " + n.getId() + " was reached in " + length);
            System.out.println("Path used: ");
            for (Node v : path){
                System.out.print(v.getId());
            }

        }
    }*/

    public void addNeighbour(Edge e){
        neighbours.add(e);
    }

    public void removeNeighbour(Edge e){
        neighbours.remove(e);
    }

    public void addHypeNeighbour(HyperEdge e){
        hypeNeighbours.add(e);
    }

    public void removeHypeNeighbour(HyperEdge e){
        hypeNeighbours.remove(e);
    }

    public ArrayList<Edge> getNeighbours(){
        ArrayList<Edge> l = new ArrayList<>();
        for (Edge e : neighbours){
            l.add(e);
        }
        return l;
    }

    public ArrayList<HyperEdge> getHypeNeighbours(){
        ArrayList<HyperEdge> l = new ArrayList<>();
        for (HyperEdge e : hypeNeighbours){
            l.add(e);
        }
        return l;
    }

    public int getId(){return id;}
    public int getDeg(){
        return neighbours.size() + hypeNeighbours.size();
    }
    public Position getPos() {return pos;}
    public ArrayList<Circuit> getImplicitCircuits(){return implicitCircuits;}

    public boolean equals(Node n){
        if (n == null){return false;}
        return id == n.getId();
    }

    @Override
    public Node clone(){
        return new Node(id, pos);
    }
}


