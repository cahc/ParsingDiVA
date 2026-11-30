The approach is like this:

1. ExtractTextDivaTsv ---> diva-embedding-input.tsv
2. EmbedDivaTsv (takes diva-embedding-input.tsv as input if not specified otherwise) --> diva-embeddings.ser
3. Optional do some checks using SIMDDotProduct
4. BuildKnnGraph --> diva-knn.bin (directed k-nearest neighbour graph)
5. ExportKnngGraphToPajek --> make symmetric (different options) and save to Pajek format for downstream analysis