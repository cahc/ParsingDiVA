# DiVA subject classification: 26 coarse and 125 fine clusters

Two-level, strictly hierarchical clustering of 26,451 DiVA publications, created on 2026-11-30 (map of the fine clusters revised on 2026-12-01). Every fine cluster lies entirely within one coarse cluster. This document records the final solution, the steps that led to it and the reasons for each choice, and how to reproduce it.

## Final solution

| Level | How it is created | Resolution (`-r`) | Clusters | Publications per cluster | Quality (CPM) | Stable clusters (seed 1 / seed 2) | Publications in stable clusters | Dissolved clusters |
|---|---|---|---|---|---|---|---|---|
| Coarse | CPM, no normalization, clustered from scratch | 0.000294768 (0.48 × density) | 26 | 71–2,595 (median 1,064) | 0.90564 | 62% / 62% (16 of 26) | 65% / 65% | 4% / 4% |
| Fine | CPM, no normalization, clustered within each coarse cluster | 0.001750184 (2.85 × density) | 125 | 11–588 (median 208) | 0.84901 | 51% / 49% | 62% / 59% | 16% / 14% |

Both levels: Leiden algorithm, 10 iterations, randomness 0.01, best of 20 random starts, at least 10 publications per cluster (`-m 10`), seed 1. Each coarse cluster holds 1–11 fine clusters (median 5).

The two stability assessments (seeds 1 and 2) flag exactly the same 16 coarse clusters as stable, and agree for 110 of the 125 fine clusters.

### Files in this folder

| File | Content |
|---|---|
| `hierarchy.tsv` | One row per publication: `node` (0-based, order of `diva.net`), `diva_id`, `coarse_cluster`, `fine_cluster`. |
| `coarse.txt` | Coarse clustering: node, cluster (tab-separated, no header; cluster 0 is the largest). |
| `fine.txt` | Fine clustering: node, cluster (cluster 0 is the largest). |
| `stability.tsv` | Stability of every cluster (seed 1): `level`, `cluster`, `n_nodes`, `coarse_cluster` (for a fine cluster, the coarse cluster it belongs to), `n_fine_clusters` (for a coarse cluster), `mean_jaccard`, `dissolved_share`, `stable`. |
| `stability_repeat_seed2.tsv` | The same assessment with seed 2. |
| `reproduce.sh` | Script that recreates all files in this folder, or only the map with other layout settings (see "How to reproduce"). |
| `diva_fine_clusters.net` | Map of the 125 fine clusters (Pajek network file): label (fine cluster number), x and y coordinates, and links between fine clusters (summed weights of the publication links between them). |
| `diva_fine_clusters.clu` | Pajek partition file: coarse cluster of each fine cluster, numbered from 1 (`coarse_cluster` + 1). |
| `diva_fine_clusters.vec` | Pajek vector file: number of publications of each fine cluster. |
| `diva_fine_clusters.json` | The same map as a VOSviewer JSON file (coarse cluster as `cluster`, numbered from 1; size as weight `Publications`). |

Cluster numbers are the same in all files. `stability.tsv` also gives the fine-to-coarse mapping.

## Data and constraints

- **Network** (`data/diva.net`, Pajek): 26,451 publications and 187,782 edges, from a 10-nearest-neighbour graph of embedded records. Each pair appears once; pairs that are mutual nearest neighbours have summed weights. Edge weights are 0.58–2.0 (2.0 = duplicate records). Degrees are 10–66 (median 13). The weighted edge density is 6.1409973 × 10⁻⁴.
- **Constraints from the analysis**, for subject areas of one university:
  - the fine level must stay usable: about 100 clusters at first, then 125 accepted;
  - no cluster may have fewer than 10 publications;
  - the coarse level was first set at 35, then 25, and finally "about 25 to 27, whichever is more stable".

## Steps and reasoning

### 1. A resolution scale with the same meaning for CPM and modularity

Resolution values mean different things for different quality functions. For modularity, 1 is the natural value. For CPM, the comparable reference is the weighted edge density of the network (total edge weight divided by the number of node pairs). At the reference resolution, a single cluster containing all nodes is about as good as all singletons, for both quality functions.

All scans therefore use resolution relative to this reference (`RunResolutionScan --relative`). On this network, CPM at 1 × density and modularity at 1 both give about 48 clusters.

### 2. Choosing a heuristic for the resolution

- **Number of clusters and variation of information (VI) between neighbouring resolution values.** The number of clusters grows smoothly, by roughly 20 times per two decades of resolution, with no long plateaus above about 10 clusters. VI between neighbouring values (0.4–1.0) showed no clear minima. It also mixes two effects: the change in resolution and the randomness of a single Leiden run. And it depends on how far apart the resolution values are. On its own, it gave little guidance.
- **Prediction strength (Tibshirani & Walther 2005): rejected.**
  - Method: split the publications into random halves, cluster each half, and assign each publication of one half to the other half's cluster it is most strongly linked to.
  - Result: the share of pairs kept together fell steadily from 0.46 (14 clusters) to 0.38 (91 clusters). The minimum per cluster fell from 0.23 to 0.10, nowhere near the usual 0.8 threshold, and there was no peak.
  - Why it fails here: halving a 10-nearest-neighbour graph leaves each publication only about 5 neighbours, which wrecks the structure being tested. The method also assumes well-separated groups, whereas research topics form a continuum.
- **Cluster-wise stability (Hennig 2007): adopted.**
  - Method: cluster random 90% subsamples of the publications from scratch, in exactly the same way as the full network. Compare each cluster with its most similar cluster in each subsample (Jaccard similarity).
  - A cluster is **stable** if its average Jaccard is at least 0.75, and **dissolved** in a subsample if its Jaccard there is at most 0.5.
  - This measures robustness to perturbation of the data, not just of the algorithm. It also directly matches the later use of the taxonomy, where new records are added.
  - In a first experiment it showed two robust scales, about 15–27 and about 105–130 clusters, with the least stable range at 55–80 clusters. It is implemented as `ClusterStability` and reported by `RunResolutionScan --stability` and `RunClusterStability`.

### 3. Quality function and normalization: CPM without normalization

Three scans with identical settings were compared:
- CPM without normalization;
- CPM with association-strength normalization;
- modularity.

Settings: 50 resolution values from 0.25 to 5 × the reference, best of 3 starts, `-m 10`, 25 subsamples, seed 1. Files: `../scan50_*`.

| Relative resolution | Clusters (CPM / modularity / association strength) | Publications in stable clusters | VI |
|---|---|---|---|
| 0.40–0.60 | 24–35 / 25–32 / 16–26 | 0.61 / 0.57 / 0.28 | 0.66 / 0.64 / 0.94 |
| 1.08–1.70 | 53–73 / 54–78 / 40–59 | 0.36 / 0.36 / 0.31 | 0.76 / 0.81 / 1.02 |
| 1.75–2.45 | 81–107 / 78–104 / 62–81 | 0.43 / 0.43 / 0.30 | 0.63 / 0.68 / 0.97 |
| 2.50–3.50 | 108–126 / 110–130 / 88–111 | 0.53 / 0.53 / 0.38 | 0.55 / 0.60 / 0.87 |

- **CPM and modularity are equivalent here.** Their agreement (NMI 0.87–0.95, ARI 0.75–0.89) is as high as each method's agreement with itself at neighbouring resolution values (NMI 0.90, ARI 0.81). The reason is that degrees vary little (10–66), so modularity's degree weighting is nearly constant.
- **Association strength is worse.** It is less stable at every granularity, and differs from CPM even at the same number of clusters (ARI 0.68–0.74). In a nearest-neighbour graph, link counts mostly reflect "hubness", not activity, so the normalization mainly reweights edges by degree:
  - the spread of edge weights grows from 2.8 to 14.5 (99th/1st percentile ratio);
  - the normalized weight correlates −0.77 with the log of the endpoints' degree product.
- **CPM was chosen over modularity** because its resolution is a fixed density threshold. Modularity's resolution depends on the total weight of the network, which changes when records are added to the frozen taxonomy.

### 4. Where the stable levels are

Results of the CPM scan from step 3:

| Relative resolution | Clusters | Publications in stable clusters |
|---|---|---|
| 0.41–0.55 | 24–30 | 59–65% (stable coarse band) |
| 1.08–1.66 | 53–73 | 29–42% (least stable) |
| 2.4 and above | about 105 and more | 46–58% (plateau) |

### 5. Focused scans of the two candidate ranges

Settings: 25 values each, best of 5 starts, 40 subsamples, seed 2 (a different seed from step 3). Files: `../coarse_cpm*`, `../fine_cpm*`.

Coarse range (0.35–0.9 × density):

| Relative resolution | Clusters | Publications in stable clusters, seed 2 | Same, step 3 scan (seed 1) | Stable clusters | Dissolved clusters |
|---|---|---|---|---|---|
| 0.35–0.43 | 19–23 | 0.48 | 0.43 | 0.42 | 0.20 |
| **0.44–0.52** | **24–27** | **0.67** | **0.64** | **0.61** | **0.13** |
| 0.53–0.57 | 27–29 | 0.59 | 0.59 | 0.52 | 0.13 |
| 0.58–0.75 | 31–37 | 0.51–0.56 | 0.52–0.53 | 0.42–0.47 | 0.17–0.20 |

- **The coarse peak at 24–27 clusters replicates** with both seeds. The best single value was at 0.48 × density: 24 clusters, 74% of publications in stable clusters.
- **Going to about 35 clusters adds no stable clusters.** There are about 17 stable clusters at both 24 and 36 clusters; the extra clusters are unstable pieces. This is why the coarse target moved from 35 to about 25.

Fine range (2.5–5.5 × density): flat. From about 112 to 188 clusters, 56–58% of publications are in stable clusters, a difference within noise. Only below about 110 clusters is it slightly lower (51%). The fine level can therefore be chosen by analytical need.

### 6. Making the levels strictly nested: top-down, not bottom-up

- **Independent levels don't nest.** Clusterings computed independently at the two resolutions are only about 91% nested: 39–51 of about 140 fine clusters have more than 10% of their publications outside their main coarse cluster. A strict hierarchy needs a nested construction. Two were implemented:
  - **Bottom-up** (`RunNetworkClustering --nested`): build the fine level, collapse each fine cluster into one node, and cluster the resulting smaller network at the coarse resolution. This is the classic approach (as in the CWTS publication-level classification). It optimizes the same CPM objective, restricted to whole fine clusters.
  - **Top-down** (`RunNetworkClustering --within`): build the coarse level, then cluster the publications within each coarse cluster at the fine resolution. CPM quality is a sum over clusters, so this optimizes the fine-level objective, restricted to clusters within coarse clusters.
- **Comparison at the final targets.** Both were assessed in the same way with `RunClusterStability`: each subsample is re-classified with the same construction. Results for seed 1 / seed 2:

| Construction | Coarse: stable clusters | Coarse: publications in stable clusters | Coarse: mean Jaccard | Fine: publications in stable clusters |
|---|---|---|---|---|
| Top-down: 26 coarse, then 125 fine within | 62% / 62% | 65% / 65% | 0.77 / 0.78 | 62% / 59% |
| Bottom-up: 125 fine, merged into 25 coarse | 36% / 44% | 39% / 47% | 0.69 / 0.70 | 61% / 60% |
| Bottom-up: 125 fine, merged into 28 coarse | 32% / 43% | 37% / 54% | 0.70 / 0.72 | 61% / 60% |

- **Top-down wins at the coarse level.** The fine level is equally stable either way; the coarse level is clearly more stable, and more consistent between seeds, top-down.
- **Why bottom-up compounds instability.** Bottom-up coarse clusters can only be assembled from whole fine clusters, and only about 60% of publications are in fine clusters that reproduce. A fine cluster that forms slightly differently in a subsample moves to a coarse cluster as a whole block, often hundreds of publications.
- **Why top-down doesn't.** The coarse level is found directly from the full network, at the granularity where the network has its most robust structure (step 5). The fine level is only constrained not to cross coarse boundaries.
- **The quality costs are small either way:** about 0.6% at the coarse level for bottom-up, and about 0.25% at the fine level for top-down. Since the coarse level is what is read as "the subject areas", making it the robust one is the better trade.

### 7. Final choice of resolutions

Five coarse resolutions across the stable band were combined with a fine level of about 125 clusters built within them, and assessed top-down (40 subsamples). The top two were repeated with seed 2.

| Coarse / fine (× density) | Coarse clusters | Coarse: stable clusters (publications in them) | Coarse: dissolved | Fine clusters | Fine: stable clusters (publications in them) |
|---|---|---|---|---|---|
| 0.44 / 2.85 | 26 | 46% (65%) | 15% | 124 | 50% (62%) |
| 0.46 / 2.95 | 26 | 46% (54%) | 8% | 125 | 50% (60%) |
| **0.48 / 2.85** | **26** | **62% (65%); repeat: 62% (65%)** | **4%** | **125** | **51% (62%); repeat: 49% (59%)** |
| 0.50 / 3.1 | 30 | 53% (66%) | 20% | 123 | 51% (59%) |
| 0.52 / 3.15 | 28 | 61% (68%); repeat: 57% (63%) | 7% | 127 | 50% (59%) |

- **Chosen: 0.48 / 2.85.** It gives identical coarse results with both seeds, the fewest dissolved coarse clusters, and the best fine level.
- **The 28-cluster option was close** on the first assessment but weaker on the repeat.

## Coarse clusters of the final solution

Stability from both assessments. The publication counts include all of the cluster's fine clusters.

| Coarse cluster | Publications | Fine clusters (of which stable) | Mean Jaccard (seed 1 / 2) | Dissolved in (seed 1 / 2) | Stable (seed 1 / 2) |
|---|---|---|---|---|---|
| 0 | 2,595 | 11 (0) | 0.73 / 0.73 | 10% / 18% | no / no |
| 1 | 2,178 | 10 (7) | 0.93 / 0.93 | 0% / 0% | yes / yes |
| 2 | 1,852 | 8 (5) | 0.79 / 0.81 | 0% / 0% | yes / yes |
| 3 | 1,757 | 7 (4) | 0.89 / 0.90 | 0% / 0% | yes / yes |
| 4 | 1,497 | 8 (2) | 0.89 / 0.89 | 0% / 0% | yes / yes |
| 5 | 1,485 | 6 (1) | 0.59 / 0.60 | 20% / 20% | no / no |
| 6 | 1,478 | 6 (5) | 0.90 / 0.91 | 0% / 0% | yes / yes |
| 7 | 1,376 | 4 (2) | 0.92 / 0.92 | 0% / 0% | yes / yes |
| 8 | 1,333 | 5 (3) | 0.88 / 0.89 | 0% / 0% | yes / yes |
| 9 | 1,321 | 7 (4) | 0.74 / 0.73 | 0% / 0% | no / no |
| 10 | 1,225 | 7 (3) | 0.91 / 0.91 | 0% / 0% | yes / yes |
| 11 | 1,085 | 5 (4) | 0.65 / 0.70 | 32% / 20% | no / no |
| 12 | 1,064 | 4 (2) | 0.75 / 0.76 | 0% / 2% | yes / yes |
| 13 | 1,055 | 6 (2) | 0.76 / 0.76 | 8% / 8% | yes / yes |
| 14 | 773 | 3 (0) | 0.81 / 0.84 | 0% / 0% | yes / yes |
| 15 | 718 | 4 (3) | 0.55 / 0.55 | 60% / 60% | no / no |
| 16 | 665 | 5 (2) | 0.52 / 0.54 | 48% / 40% | no / no |
| 17 | 596 | 2 (2) | 0.94 / 0.95 | 2% / 2% | yes / yes |
| 18 | 543 | 4 (3) | 0.78 / 0.83 | 5% / 0% | yes / yes |
| 19 | 507 | 3 (2) | 0.68 / 0.69 | 0% / 8% | no / no |
| 20 | 300 | 2 (2) | 0.70 / 0.59 | 20% / 38% | no / no |
| 21 | 265 | 2 (1) | 0.62 / 0.64 | 38% / 35% | no / no |
| 22 | 264 | 2 (2) | 0.87 / 0.89 | 0% / 0% | yes / yes |
| 23 | 252 | 2 (1) | 0.58 / 0.59 | 40% / 40% | no / no |
| 24 | 196 | 1 (1) | 0.76 / 0.83 | 18% / 8% | yes / yes |
| 25 | 71 | 1 (1) | 0.77 / 0.86 | 25% / 15% | yes / yes |

**Reading the table:**
- **Clusters 15, 16, 23 and 21** dissolve in 35–60% of the subsamples. They are better presented as mixed or interdisciplinary areas than as firm subject areas.
- **Cluster 0**, the largest, is borderline (mean Jaccard 0.73, just below the 0.75 threshold). None of its 11 fine clusters is stable, so its internal structure is fluid.
- **Clusters 24 and 25** consist of a single fine cluster each: distinct topics that don't merge with anything at the coarse resolution.

## Map of the fine clusters

The fine clusters are mapped as nodes (`RunClusterMap`), rather than the 26,451 publications.
- **Links:** two fine clusters are linked with the total weight of the publication links between them; links within a fine cluster are left out. This gives 2,135 links between the 125 clusters. These are sums of the raw publication-link weights used by the clustering; there is no normalization at the publication level.
- **Normalization:** association strength at the level of the cluster network, with each cluster's link strength (its total link weight to other clusters) as its weight. This is the normalization VOSviewer applies to these files.
- **Layout:** VOS layout technique with attraction 1 and repulsion −1 (VOSviewer's defaults are 2 and 1), best of 20 random starts (seed 1).
- **Coordinates:** standardized, as in VOSviewer: centered, horizontal axis of largest variance, average distance between clusters equal to one.

The first version of the map (2026-11-30) used VOSviewer's defaults and the cluster sizes as weights. On 2026-12-01 it was replaced by the current map, which is easier to read. The first version is kept as `../layout_comparison/a_2_r_1_size.*`. The comparison behind the change is in `../layout_comparison/` (see "Other evidence"), and `four_layouts.svg` there shows the four combinations side by side.

### Layout: attraction 1, repulsion −1

In the VOS layout, two linked clusters attract each other with a force proportional to their normalized link times distance^(attraction − 1). Every pair of clusters repels with a force proportional to distance^(repulsion − 1).
- **Attraction 2, repulsion 1:** the repulsion is the same at every distance, so nothing keeps strongly related clusters apart. The attraction grows with distance, so long links dominate the fit. The overall shape is right, but the dense core is crushed.
- **Attraction 1, repulsion −1:** the repulsion grows as 1/distance² at short distances. This keeps a minimum spacing between clusters and fills the map evenly. The attraction is constant, so long links count for less and local neighbourhoods count for more.

All four combinations below use seed 1 and 20 random starts, and all maps are scaled to an average distance of 1.

| | 2 / 1 / size (first version) | 2 / 1 / links | 1 / −1 / size | 1 / −1 / links (final) |
|---|---|---|---|---|
| Unevenness of spacing (coefficient of variation of each cluster's distance to its nearest cluster) | 0.69 | 0.69 | 0.25 | 0.26 |
| Pairs of clusters less than 0.05 apart (nearly on top of each other) | 38 | 38 | 0 | 1 |
| Share of each cluster's 5 nearest clusters in the map that are among its 5 most strongly linked clusters | 28% | 28% | 43% | 43% |
| Share of each cluster's 5 nearest clusters in the map that are in the same coarse cluster (48% of its 5 most strongly linked clusters are) | 31% | 31% | 48% | 45% |
| Average link length, weighted by link weight | 0.36 | 0.39 | 0.40 | 0.43 |
| Rank of fine clusters 60 and 107 by distance from the centre (1 = furthest) | 1, 2 | 66, 61 | 1, 2 | 45, 48 |

What attraction 1 and repulsion −1 change:
- **Same overall arrangement.** With the same weights, the 2/1 and 1/−1 maps agree closely after rotation and scaling (Procrustes R² 0.94). The change unpacks the crowded core rather than rearranging the map.
- **Even spacing.** No clusters lie on top of each other, which leaves room for circles and labels.
- **More faithful neighbourhoods.** A cluster's nearest clusters in the map are its most strongly linked clusters 43% of the time instead of 28%. Fine clusters of the same coarse cluster are also more often neighbours.
- **The cost.** Strongly linked clusters are slightly further apart relative to the size of the map (0.36 → 0.40 with cluster sizes). Each coarse cluster also covers a somewhat larger area, because the even spacing doesn't let its fine clusters pile up (see "Coarse clusters together" under "How to reproduce").

The values of the quality function that `RunClusterMap` prints can't be compared between attraction/repulsion settings, because each setting has its own quality function.

### Cluster weights: link strength

Association strength divides the link between two clusters by the product of their weights. Two weights were considered:
- the cluster size;
- the cluster's link strength, its total link weight to other clusters. This is what VOSviewer uses when it only has the cluster network.

In a nearest-neighbour network every publication has about the same number of links, so a cluster's link strength is roughly its size times its external share (the share of its link weight that goes to other clusters). On DiVA that share is 1.5–26% (median 12%).
- **With sizes,** the normalized link is proportional to the density of links between the two clusters. That is the quantity CPM compares with the resolution when deciding whether to merge them.
- **With link strengths,** each cluster's external share is divided out as well. A cluster with few links to other clusters is then drawn closer to the clusters it is linked to, as if it were better connected than it is.

With attraction 1 and repulsion −1:

| | Cluster size | Link strength (used) |
|---|---|---|
| Neighbours shared between the two maps (5 nearest clusters) | 53% | |
| Correlation of distance from centre with external share | −0.57 | −0.11 |
| Distance from centre (median / max) | 0.74 / 1.57 | 0.75 / 1.27 |
| Fine clusters 60 and 107 | on the outer edge, furthest from the centre of all clusters (rank 1 and 2) | on the outer edge, but in a dent of it, closer to the centre than most edge clusters (rank 45 and 48) |
| Nearest clusters among the most strongly linked / in the same coarse cluster | 43% / 48% | 43% / 45% |

Link strength was chosen for readability. No clusters are far out on the periphery stretching the map, so the 125 clusters fill it evenly and each gets more room.

The costs:
- **The degree of isolation isn't visible in the map.** The most isolated clusters (60, 107, 64 and 73) still lie together on the outer edge of the map, with no clusters beyond them. But about 30 ordinary clusters are on the outer edge too, and these four sit in a dent of the edge rather than further out. Cluster 60 is at 1.09 times the median distance from the centre, whereas the edge clusters are at 1.33 times in the median. So the map shows them at the edge, but not that a subject area which keeps 98.5% of its links within itself is far more isolated than its neighbours on the edge.
- **It is less consistent with the CPM clustering.** The positions no longer follow the link density that CPM uses.
- **It amplifies boundary noise.** A cluster's external share depends on where the cluster boundaries were drawn, and that noise affects its position.

Because the map doesn't show how isolated they are, these fine clusters, which send the smallest shares of their link weight to other clusters, should be pointed out when the map is presented:

| Fine cluster | Publications | Coarse cluster | Links to other clusters | Distance from centre | Rank (1 = furthest) |
|---|---|---|---|---|---|
| 60 | 213 | 22 | 1.5% | 0.82 | 45 |
| 107 | 51 | 22 | 2.8% | 0.81 | 48 |
| 64 | 196 | 24 | 3.8% | 0.78 | 50 |
| 73 | 165 | 19 | 4.4% | 0.76 | 59 |
| 70 | 173 | 19 | 5.1% | 0.67 | 81 |
| 122 | 17 | 23 | 5.1% | 0.75 | 65 |

Fine clusters 60 and 107 together make up coarse cluster 22, and fine cluster 64 is coarse cluster 24 on its own: these are isolated subject areas at both levels. `../layout_comparison/variant_table.py` recomputes this table.

`--cluster-weights size` gives the map with the cluster sizes. Keep the coordinates from these files rather than re-running the layout in VOSviewer, which would replace them with a layout from its own settings.

### Result

The coarse level is visible in the map. Of each fine cluster's five nearest clusters in the map, 45% belong to the same coarse cluster; of its five most strongly linked clusters, 48% do. Fine clusters of the same coarse cluster are on average 0.33 times as far apart as fine clusters of different coarse clusters. With the coarse clusters assigned at random, this ratio would be about 1.0.

The files can be opened in VOSviewer:
- **Pajek:** the network file with the partition and vector files. Choose the vector as the weight (circle size) and the partition as the clusters (colours).
- **JSON:** the JSON file, also in VOSviewer Online.

The partition and cluster numbers in these files are the coarse cluster numbers of `hierarchy.tsv` plus one. The labels are the fine cluster numbers; descriptive labels can be added with `--cluster-labels` once the topics have been named.

## How to reproduce

Everything is deterministic. A fresh run of `reproduce.sh` (2026-12-01, with the jar built from commit 5917471; about 70 seconds on 16 cores) recreated every result file in this folder byte for byte: both clusterings, both stability files, `hierarchy.tsv` and the four map files.

**Software.**
- **Package:** this package (fork of CWTSLeiden/networkanalysis), branch `master` from commit 5917471 on, a version that includes `RunNetworkClustering --within`, `RunClusterStability`, and `RunClusterMap` with `--cluster-weights`.
- **Building:** run `JAVA_HOME=<Java 17> ./gradlew shadowJar` from the repository root. The jar is written to `build/libs/networkanalysis-<version>.jar`. Gradle needs Java 17.
- **Running:** any Java from version 8 up can run the jar; the check above used Java 25.

### With the script

Run from the repository root:

```bash
# Everything: clusterings, stability, hierarchy.tsv, and the map (into data/results/diva/reproduced).
data/results/diva/final2/reproduce.sh

# Only the map, from the final clusterings, with other layout settings
# (here the first version of the map: VOSviewer's defaults and cluster sizes).
data/results/diva/final2/reproduce.sh --map-only --attraction 2 --repulsion 1 --cluster-weights size --map-name map_first_version

# Replace the final files in this folder.
data/results/diva/final2/reproduce.sh --out data/results/diva/final2
```

By default the output goes to `data/results/diva/reproduced`, so the final files are not overwritten. `--help` lists all options. The clustering settings are fixed at the top of the script; the map settings can be changed with options:

| Option | Default | Meaning |
|---|---|---|
| `--attraction <a>` | 1 | Attraction of the VOS layout technique (VOSviewer's default is 2). Must be greater than the repulsion. See "Layout: attraction 1, repulsion −1". |
| `--repulsion <r>` | -1 | Repulsion of the VOS layout technique (VOSviewer's default is 1). |
| `--cluster-weights <w>` | `links` | Weight of a fine cluster in the normalization: `links` (total link weight to other clusters, as VOSviewer uses) or `size` (number of publications). See "Cluster weights: link strength". |
| `--normalization <n>` | `AssociationStrength` | `AssociationStrength`, `Fractionalization`, or `none`. |
| `--map-starts <n>` | 20 | Random starts of the layout; the best layout is kept. |
| `--map-seed <seed>` | 1 | Seed of the layout. |
| `--labels <file>` | cluster numbers | Labels of the fine clusters, one per line, starting with cluster 0 (for instance topic names). |
| `--map-name <name>` | `diva_fine_clusters` | Base name of the four map files. |
| `--fine`, `--coarse` | the files in this folder | Clusterings used with `--map-only`. |

How the layout parameters change this map. Each variant was run with `--map-only` and compared with the final map (attraction 1, repulsion −1, link strengths). The maps are in `../layout_comparison/`, and `variant_table.py` there recomputes the table.
- **Coarse clusters together:** the average distance between fine clusters of the same coarse cluster, divided by the average distance between fine clusters of different coarse clusters. Lower means more clearly separated coarse clusters.
- **Spacing unevenness:** the coefficient of variation of each cluster's distance to its nearest cluster. Lower means more evenly spread clusters.
- **Link neighbours:** the share of each cluster's 5 nearest clusters in the map that are among its 5 most strongly linked clusters.
- **Coarse neighbours:** the share of each cluster's 5 nearest clusters in the map that are in the same coarse cluster. For comparison, 48% of its 5 most strongly linked clusters are.
- **Shared with the final map:** the share of each cluster's 5 nearest clusters that are the same as in the final map.

| Attraction / repulsion / cluster weights | Coarse clusters together | Distance from centre (median / 90th percentile / max) | Spacing unevenness | Link neighbours | Coarse neighbours | Shared with the final map |
|---|---|---|---|---|---|---|
| **1 / −1 / links (final)** | **0.33** | **0.75 / 1.05 / 1.27** | **0.26** | **43%** | **45%** | **100%** |
| 1 / 0 / links | 0.25 | 0.77 / 1.03 / 1.21 | 0.95 | 45% | 52% | 68% |
| 2 / 0 / links | 0.32 | 0.77 / 1.03 / 1.25 | 0.32 | 31% | 34% | 57% |
| 2 / 1 / links | 0.29 | 0.76 / 1.04 / 1.29 | 0.69 | 28% | 31% | 51% |
| 1 / −1 / size | 0.28 | 0.74 / 1.11 / 1.57 | 0.25 | 43% | 48% | 53% |
| 2 / 1 / size (first version) | 0.27 | 0.69 / 1.17 / 2.12 | 0.69 | 28% | 31% | 44% |

- **Attraction 1, repulsion 0** (the LinLog model) packs each coarse cluster most tightly and has the most faithful neighbourhoods. But the clusters clump together: its spacing is the most uneven (0.95), so circles and labels overlap within each clump.
- **Attraction 2** (with repulsion 0 or 1) gives less faithful neighbourhoods (28–31%), and with repulsion 1 the core of the map is crowded.
- **The final setting** has even spacing and nearly the neighbourhood fidelity of attraction 1 with repulsion 0.

### Command by command

The script runs these commands (paths relative to the repository root; `networkanalysis.jar` stands for the jar in `build/libs`):

```bash
# 1. Coarse level (0.48 x density): 26 clusters.
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunNetworkClustering -r 0.000294768 -s 20 -m 10 --seed 1 -o coarse.txt data/diva.net

# 2. Fine level within the coarse clusters (2.85 x density): 125 clusters.
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunNetworkClustering -r 0.001750184 -s 20 -m 10 --seed 1 --within --input-clustering coarse.txt -o fine.txt data/diva.net

# 3. Stability of both levels (top-down construction is the default), with seeds 1 and 2.
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunClusterStability --clustering fine.txt -r 0.001750184 --coarse-clustering coarse.txt --coarse-resolution 0.000294768 -s 20 -m 10 --subsamples 40 --seed 1 -o stability.tsv data/diva.net
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunClusterStability --clustering fine.txt -r 0.001750184 --coarse-clustering coarse.txt --coarse-resolution 0.000294768 -s 20 -m 10 --subsamples 40 --seed 2 -o stability_repeat_seed2.tsv data/diva.net

# 4. hierarchy.tsv: node, DiVA ID (vertex label in diva.net), coarse cluster, fine cluster.
{ printf 'node\tdiva_id\tcoarse_cluster\tfine_cluster\n'; paste <(awk 'NR == 1 { n = $NF; next } NR <= n + 1 { if (match($0, /"[^"]*"/)) print substr($0, RSTART + 1, RLENGTH - 2); else print $2 }' data/diva.net) coarse.txt fine.txt | awk -F'\t' 'BEGIN { OFS = "\t" } { print $2, $1, $3, $5 }'; } > hierarchy.tsv

# 5. Map of the fine clusters, with all layout settings explicit.
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunClusterMap --clustering fine.txt --coarse-clustering coarse.txt -n AssociationStrength --cluster-weights links -a 1 -r -1 -s 20 --seed 1 -o diva_fine_clusters --output-vosviewer diva_fine_clusters.json data/diva.net
```

`RunClusterMap` without arguments lists all its options.

### Scans behind steps 3–5

Each run also writes an HTML report with `--output-html`.

```bash
# Step 3: three quality functions, 50 values, 0.25-5 x reference.
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunResolutionScan --relative --from 0.25 --to 5 --n-resolutions 50 -m 10 -s 3 --stability 25 --seed 1 -o scan50_cpm.tsv data/diva.net
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunResolutionScan -n AssociationStrength --relative --from 0.25 --to 5 --n-resolutions 50 -m 10 -s 3 --stability 25 --seed 1 -o scan50_as.tsv data/diva.net
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunResolutionScan -q Modularity --relative --from 0.25 --to 5 --n-resolutions 50 -m 10 -s 3 --stability 25 --seed 1 -o scan50_mod.tsv data/diva.net

# Step 5: focused scans.
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunResolutionScan --relative --from 0.35 --to 0.9 --n-resolutions 25 -m 10 -s 5 --stability 40 --seed 2 -o coarse_cpm.tsv data/diva.net
java -cp networkanalysis.jar nl.cwts.networkanalysis.run.RunResolutionScan --relative --from 2.5 --to 5.5 --n-resolutions 25 -m 10 -s 5 --stability 40 --seed 2 -o fine_cpm.tsv data/diva.net
```

Bottom-up comparison (step 6): `RunNetworkClustering -r 0.002069516` (3.37 × density, 125 clusters), then `--nested --input-clustering` at `-r 0.000282486` (0.46 ×, 25 clusters) or `-r 0.000294768` (0.48 ×, 28 clusters). Both use `-s 20 -m 10 --seed 1` and are assessed with `RunClusterStability --construction bottom-up`.

## Caveats

- **Stability values are estimates.** Each comes from one reference clustering and 25–40 subsamples, and fluctuates by about ±0.05–0.1 between neighbouring resolution values and between seeds. That's why choices were based on ranges and repeated assessments, not single values.
- **Stability is relative to the procedure.** "Stable" means a cluster is reproduced when 10% of the publications are left out and the same procedure is run again. It says nothing about whether a cluster corresponds to an organizational unit or a subject classification such as the Swedish standard for research subjects. Comparing with DiVA's subject codes would be a useful external check.
- **Later updates.** To add new records without changing this taxonomy, freeze the fine level and run `RunNetworkUpdate` on it with the same settings (CPM, no normalization, `-r 0.001750184`). Each new record's coarse cluster then follows from the fine-to-coarse mapping in `stability.tsv`, so the hierarchy stays strict. Novel groups that are added as new fine clusters (`--add-novel-clusters`) still need to be assigned to a coarse cluster.

## Other evidence (in `data/results/diva/`)

| Path | Content |
|---|---|
| `scan50_cpm.*`, `scan50_as.*`, `scan50_mod.*` | Step 3 scans (tables, clusterings, per-cluster stability, HTML reports). |
| `coarse_cpm.*`, `fine_cpm.*` | Step 5 focused scans. |
| `stability/` | Step 2 experiments (prediction strength, first stability experiment), the comparison scripts for step 3 (`compare.py`, `degree.py`), and the first top-down experiment (`TopDownExperiment.java`). |
| `layout_comparison/` | The map's layout variants (Pajek and VOSviewer files, named by attraction, repulsion and cluster weights; `a_2_r_1_size.*` is the first version of the map). Also `four_layouts.svg`, which shows four variants side by side, coloured by each cluster's share of links to other clusters, and the scripts `layout_metrics.py`, `variant_table.py` and `plot_maps.py`. |

An earlier 25/112 version of the hierarchy, replaced when 125 fine clusters were accepted, has been deleted.
