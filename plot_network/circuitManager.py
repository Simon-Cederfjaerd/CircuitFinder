f = open("Circuits.csv")

g = open("ReformattedCircuits.csv", "w")

lines = f.readlines()
g.write("Capacity,A,B\n")
for line in lines[1:]:
    arr = line.strip().split(",")
    capacity = arr[0]
    for i in range(2, len(arr)):
        v1 = arr[i-1].strip()
        v2 = arr[i].strip()
        g.write(f"{capacity},{v1},{v2}\n")