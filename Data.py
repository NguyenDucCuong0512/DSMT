import time
import csv
import networkx as nx
import osmnx as ox

t0 = time.perf_counter()

center_point = (20.995940, 105.807693)

# ==========================================
# 1. THU THẬP DỮ LIỆU
# ==========================================

G = ox.graph_from_point(
    center_point,
    dist=2000,
    network_type="drive",
    simplify=True
)

# Lọc thành phần liên thông mạnh lớn nhất
largest_scc = max(
    nx.strongly_connected_components(G),
    key=len
)

G = G.subgraph(largest_scc).copy()

# ==========================================
# 2. KIỂM TRA TRỌNG SỐ
# ==========================================

assert all(
    "length" in data and data["length"] >= 0
    for _, _, data in G.edges(data=True)
)

# ==========================================
# 3. THỐNG KÊ ĐỒ THỊ
# ==========================================

V = G.number_of_nodes()
E = G.number_of_edges()

print(f"Xong sau {time.perf_counter() - t0:.2f}s")
print("Số đỉnh (V):", V)
print("Số cạnh (E):", E)
print("Bậc ra trung bình:", E / V)
print("Bậc trung bình:", 2 * E / V)
print("Liên thông mạnh:", nx.is_strongly_connected(G))
print("Kiểu đồ thị:", type(G).__name__)

# ==========================================
# 4. ĐÁNH LẠI ID CÁC ĐỈNH
# ==========================================

node_mapping = {
    node: i for i, node in enumerate(G.nodes())
}

# ==========================================
# 5. XUẤT DANH SÁCH ĐỈNH
# ==========================================

with open("nodes.csv", "w", newline="", encoding="utf-8") as f:
    writer = csv.writer(f)
    writer.writerow(["id", "latitude", "longitude"])

    for node, data in G.nodes(data=True):
        writer.writerow([
            node_mapping[node],
            data["y"],
            data["x"]
        ])

# ==========================================
# 6. XUẤT DANH SÁCH CẠNH
# ==========================================

with open("edges.csv", "w", newline="", encoding="utf-8") as f:
    writer = csv.writer(f)
    writer.writerow(["source", "target", "weight"])

    for u, v, key, data in G.edges(keys=True, data=True):
        writer.writerow([
            node_mapping[u],
            node_mapping[v],
            data["length"]
        ])

# ==========================================
# 7. LƯU BẢNG ÁNH XẠ ID
# ==========================================

with open("node_mapping.csv", "w", newline="", encoding="utf-8") as f:
    writer = csv.writer(f)
    writer.writerow(["java_id", "osm_id"])

    for node, new_id in node_mapping.items():
        writer.writerow([new_id, node])

# ==========================================
# 8. LƯU ĐỒ THỊ GỐC
# ==========================================

ox.save_graphml(G, filepath="road_network.graphml")

print("Đã xuất dữ liệu thành công!")

import matplotlib.pyplot as plt
from shapely.geometry import LineString

# ==========================================
# 9. CHỌN ĐỈNH NGUỒN VÀ ĐỈNH ĐÍCH
# ==========================================

# Chọn đỉnh nguồn gần tọa độ trung tâm nhất
s = ox.distance.nearest_nodes(
    G,
    X=center_point[1],
    Y=center_point[0]
)

# Chọn đỉnh đích xa nguồn nhất theo khoảng cách địa lý
t = max(
    (n for n in G.nodes if n != s),
    key=lambda n: ox.distance.great_circle(
        G.nodes[s]["y"],
        G.nodes[s]["x"],
        G.nodes[n]["y"],
        G.nodes[n]["x"]
    )
)

print("Đỉnh nguồn s (OSM ID):", s)
print("Đỉnh đích t (OSM ID):", t)

print("Đỉnh nguồn s (Java ID):", node_mapping[s])
print("Đỉnh đích t (Java ID):", node_mapping[t])

# Chọn đỉnh nguồn S gần tâm đồ thị nhất
s = ox.distance.nearest_nodes(
    G,
    X=center_point[1],
    Y=center_point[0]
)

# Lưu ID của S để sử dụng trong Java
with open("source.txt", "w") as f:
    f.write(str(node_mapping[s]))

print("Đỉnh nguồn S (OSM ID):", s)
print("Đỉnh nguồn S (Java ID):", node_mapping[s])

# ==========================================
# 10. VẼ ĐỒ THỊ
# ==========================================

fig, ax = ox.plot_graph(
    G,
    figsize=(18, 18),
    bgcolor="#101820",
    node_color="#00E5FF",
    node_size=9,
    node_alpha=0.9,
    node_zorder=3,
    edge_color="#AAAAAA",
    edge_linewidth=0.8,
    edge_alpha=0.6,
    show=False,
    close=False
)

# ==========================================
# 11. VẼ MŨI TÊN CHỈ HƯỚNG
# ==========================================

for u, v, key, data in G.edges(keys=True, data=True):

    # Tọa độ hai đầu cạnh
    x1, y1 = G.nodes[u]["x"], G.nodes[u]["y"]
    x2, y2 = G.nodes[v]["x"], G.nodes[v]["y"]

    # Giữ nguyên hình dạng thực tế của đoạn đường
    geometry = data.get("geometry")

    if geometry is None:
        geometry = LineString([
            (x1, y1),
            (x2, y2)
        ])

    if geometry.length == 0:
        continue

    # Xác định vị trí đặt mũi tên trên cạnh
    p1 = geometry.interpolate(0.50, normalized=True)
    p2 = geometry.interpolate(0.70, normalized=True)

    # Vẽ mũi tên
    ax.annotate(
        "",
        xy=(p2.x, p2.y),
        xytext=(p1.x, p1.y),
        arrowprops=dict(
            arrowstyle="-|>",
            color="#DDDDDD",
            lw=0.7,
            mutation_scale=7,
            shrinkA=0,
            shrinkB=0,
            alpha=0.8
        ),
        zorder=2
    )

# ==========================================
# 12. ĐÁNH DẤU ĐỈNH NGUỒN S
# ==========================================

ax.scatter(
    G.nodes[s]["x"],
    G.nodes[s]["y"],
    c="#39FF88",
    s=180,
    edgecolors="white",
    linewidths=1.5,
    label=f"Source s = {node_mapping[s]}",
    zorder=10
)

ax.annotate(
    "s",
    (G.nodes[s]["x"], G.nodes[s]["y"]),
    xytext=(10, 10),
    textcoords="offset points",
    color="#39FF88",
    fontsize=20,
    fontweight="bold",
    zorder=11
)


# ==========================================
# 14. TIÊU ĐỀ VÀ CHÚ THÍCH
# ==========================================

ax.set_title(
    "DIRECTED WEIGHTED ROAD NETWORK\n"
    f"Vertices: {V} | Edges: {E}",
    fontsize=22,
    color="white",
    fontweight="bold",
    pad=20
)

ax.legend(
    loc="upper right",
    facecolor="#101820",
    edgecolor="white",
    labelcolor="white",
    fontsize=12
)

fig.text(
    0.5, 0.02,
    "Data source: OpenStreetMap contributors",
    color="white",
    fontsize=10,
    ha="center"
)

# Lưu ảnh chất lượng cao
fig.savefig(
    "road_network_directed.png",
    dpi=300,
    bbox_inches="tight",
    facecolor=fig.get_facecolor()
)

plt.show()