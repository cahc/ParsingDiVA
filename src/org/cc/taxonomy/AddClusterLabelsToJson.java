package org.cc.taxonomy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;

import static org.cc.taxonomy.LLMLabeling.readSavedLabels;

public class AddClusterLabelsToJson {

    public static void main(String[] args) throws IOException {


        /*

            READ DATA FROM THE LLM CLUSTERING EXERCISE

         */


        Map<Integer, PrepareInputForLabeling.ClusterInput> clusters = PrepareInputForLabeling.read(Path.of("fine-cluster-labeling-input.json"));
        Map<Integer, LLMLabeling.ClusterLabel> labels = readSavedLabels(Path.of("fine-cluster-labels.json"), clusters.keySet());

        System.out.println("Reading " +  labels.size() + " LLM generated cluster labels" );




        String inputNetworkFileJson = "src\\org\\cc\\taxonomy\\v20261201\\diva_fine_clusters.json";
        String outputNetworkFileJson = "src\\org\\cc\\taxonomy\\v20261201\\diva_fine_clusters_with_llm_labels.json";

        InputStream reader =  new FileInputStream( inputNetworkFileJson);
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(reader);
        ObjectNode objectNode = (ObjectNode) root;
        ArrayNode itemArray = (ArrayNode)objectNode.get("network").get("items") ;

        for(int i=0; i< itemArray.size(); i++) {

            ObjectNode item = (ObjectNode)itemArray.get(i); //mutable
            int key = item.get("label").asInt();
            item.put("label", key + ". " + labels.get(key).label() );

        }



        //add a configuration object
        ObjectNode configurationNode = mapper.createObjectNode();;
        ObjectNode parameters = mapper.createObjectNode();
        parameters.put("scale", 1.0f);
        parameters.put("item_size_variation",1.0f);
        parameters.put("max_label_length",50); //long labels
        parameters.put("max_n_links",150);

        configurationNode.set("parameters",parameters);
        objectNode.set("config",configurationNode);

        String rootUpdate = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        BufferedWriter writer = new BufferedWriter( new OutputStreamWriter( new FileOutputStream( new File(outputNetworkFileJson)), StandardCharsets.UTF_8) );
        writer.write(rootUpdate);
        writer.flush();
        writer.close();



    }



}
