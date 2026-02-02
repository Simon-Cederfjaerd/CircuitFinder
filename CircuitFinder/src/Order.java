public class Order {
    double tonnage;
    int orig;
    int dest;

    public Order(int orig, int dest, double tonnage){
        this.tonnage = tonnage;
        this.orig = orig;
        this.dest = dest;
    }

    public int getOrig(){return orig;}
    public int getDest(){return dest;}
    public double getTonnage(){return tonnage;}
}
