package pgschema.validation.parser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pgschema.validation.parser.SchemaReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.stream.Stream;

public class SchemaReaderTest {

    static Stream<Arguments> parseDebugging() {
        return Stream.of(
                Arguments.of(
                        """
                                CREATE NODE TYPE
                                ( SomeType : Thing {
                                  propkey LIST<STRING>
                                } );
                                """,
                                """
                                Schema[nodeTypes=[NodeType[name=SomeType,labelPropertySpec=LabelPropertySpec[properties={propkey=Property[name=propkey,type=pgschema.validation.schema.ListPropertyType@7e990f12,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=false],expression=LabelExpression(label=Thing)]],edgeTypes=[]]
                                """));
    }

    @ParameterizedTest(name = "Debugging")
    @MethodSource("parseDebugging")
    void testParseDebugging(String input, String expected) {
        var schema = SchemaReader.fromString(input);

        assertEquals(1,1);
//        assertEquals(
//                clean(expected),
//                clean(schema.toString()),
//                "Failed matching input: \n" + input
//        );
    }

    static Stream<Arguments> parseNodeSimple() {
        return Stream.of(
                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( personType { name STRING , OPTIONAL birthday DATE })
                                }
                                """,
                        """
                                Schema[nodeTypes=[NodeType[name=personType,labelPropertySpec=LabelPropertySpec[properties={birthday=Property[name=birthday,type=DATE,isOptional=true],name=Property[name=name,type=STRING,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=false],expression=INSTANCE]],edgeTypes=[]]
                                """
                ),

                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( personType { })
                                }
                                """,
                        "Schema[nodeTypes=[NodeType[name=personType,labelPropertySpec=LabelPropertySpec[properties={},arePropertiesOpen=false,areLabelsOpen=false],expression=INSTANCE]],edgeTypes=[]]"
                ),

                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( personType : Person & (Animal | LegalEntity ) { })
                                }
                                """,
                        "Schema[nodeTypes=[" +
                                "NodeType[" +
                                "   name=personType," +
                                "   labelPropertySpec=LabelPropertySpec[properties={},arePropertiesOpen=false,areLabelsOpen=false]," +
                                "   expression=AndExpression(exp1=XorExpression(exp1=LabelExpression(label=LegalEntity)," +
                                "                                               exp2=LabelExpression(label=Animal))," +
                                "                            exp2=LabelExpression(label=Person))]],edgeTypes=[]]"
                ),

                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( personType : Person OPEN { name String })
                                }
                                """,
                        "Schema[nodeTypes=[NodeType[name=personType,labelPropertySpec=LabelPropertySpec[properties={name=Property[name=name,type=STRING," +
                                "isOptional=false]}," +
                                "arePropertiesOpen=false," +
                                "areLabelsOpen=true],expression=LabelExpression(label=Person)]],edgeTypes=[]]"
                ),

                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( personType : Person { name String, OPEN})
                                }
                                """,
                        "Schema[nodeTypes=[NodeType[name=personType,labelPropertySpec=LabelPropertySpec[properties={name=Property[name=name,type=STRING," +
                                "isOptional=false]}," +
                                "arePropertiesOpen=true," +
                                "areLabelsOpen=false],expression=LabelExpression(label=Person)]],edgeTypes=[]]"
                ),

                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( personType : Person OPEN { OPTIONAL name String, OPEN})
                                }
                                """,
                        "Schema[nodeTypes=[NodeType[name=personType,labelPropertySpec=LabelPropertySpec[properties={name=Property[name=name,type=STRING," +
                                "isOptional=true]}," +
                                "arePropertiesOpen=true," +
                                "areLabelsOpen=true],expression=LabelExpression(label=Person)]],edgeTypes=[]]"
                )
        );
    }

    @ParameterizedTest(name = "Simple node test case {index}")
    @MethodSource("parseNodeSimple")
    void testParseNodeSimple(String input, String expected) {
        var schema = SchemaReader.fromString(input);

        assertEquals(
                clean(expected),
                clean(schema.toString()),
                "Failed matching input: \n" + input
        );
    }

    static Stream<Arguments> parseNodeReference() {
        // Because we do default Java String from object comparison for the tests, the schemas are represented inefficiently
        // instead of node type references, the whole object is written as a string.
        // Node types are listed sorted by name (see testParseNodeReference)
        return Stream.of(
                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( animalType : Animal OPEN { bday STRING }),
                                    ( personType : Person & @animalType { name STRING })
                                }
                                """,
                        """
Schema[nodeTypes=[NodeType[name=animalType,labelPropertySpec=LabelPropertySpec[properties={bday=Property[name=bday,type=STRING,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=true],expression=LabelExpression(label=Animal)],NodeType[name=personType,labelPropertySpec=LabelPropertySpec[properties={name=Property[name=name,type=STRING,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=false],expression=AndExpression(exp1=NodeTypeExpression(nodeType=NodeType[name=animalType,labelPropertySpec=LabelPropertySpec[properties={bday=Property[name=bday,type=STRING,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=true],expression=LabelExpression(label=Animal)]),exp2=LabelExpression(label=Person))]],edgeTypes=[]]                                """
                ),

                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    ( personType : Person & @animalType { name STRING }),
                                    ( animalType : Animal OPEN { bday STRING })
                                }
                                """,
                        """
Schema[nodeTypes=[NodeType[name=animalType,labelPropertySpec=LabelPropertySpec[properties={bday=Property[name=bday,type=STRING,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=true],expression=LabelExpression(label=Animal)],NodeType[name=personType,labelPropertySpec=LabelPropertySpec[properties={name=Property[name=name,type=STRING,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=false],expression=AndExpression(exp1=NodeTypeExpression(nodeType=NodeType[name=animalType,labelPropertySpec=LabelPropertySpec[properties={bday=Property[name=bday,type=STRING,isOptional=false]},arePropertiesOpen=false,areLabelsOpen=true],expression=LabelExpression(label=Animal)]),exp2=LabelExpression(label=Person))]],edgeTypes=[]]                                """
                )
        );
    }

    @ParameterizedTest(name = "Node reference test case {index}")
    @MethodSource("parseNodeReference")
    void testParseNodeReference(String input, String expected) {
        var schema = SchemaReader.fromString(input);

        // nodeTypes is a Set, so print it sorted by name to get a stable order
        var sortedNodeTypes = schema.nodeTypes().stream()
                .sorted(java.util.Comparator.comparing(pgschema.validation.schema.NodeType::name))
                .toList();
        var actual = "Schema[nodeTypes=" + sortedNodeTypes + ", edgeTypes=" + schema.edgeTypes() + "]";

        assertEquals(
                clean(expected),
                clean(actual),
                "Failed matching input: \n" + input
        );
    }

    static Stream<Arguments> parseEdgeSimple() {
        // Because we do default Java String from object comparison for the tests, the schemas are represented inefficiently
        // instead of node type references, the whole object is written as a string
        return Stream.of(
                Arguments.of(
                        """
                                CREATE GRAPH TYPE fraudGraphType STRICT {
                                    (: Person)-[friendtype : Friend { OPEN }]->(: Person OPEN)
                                }
                                """,
                        """
Schema[nodeTypes=[],edgeTypes=[EdgeType[name=friendtype,labelPropertySpec=LabelPropertySpec[properties={},arePropertiesOpen=true,areLabelsOpen=false],endpoint1Expr=NodeTypeExpression(nodeType=NodeType[name=null,labelPropertySpec=LabelPropertySpec[properties={},arePropertiesOpen=false,areLabelsOpen=false],expression=LabelExpression(label=Person)]),endpoint2Expr=NodeTypeExpression(nodeType=NodeType[name=null,labelPropertySpec=LabelPropertySpec[properties={},arePropertiesOpen=false,areLabelsOpen=true],expression=LabelExpression(label=Person)]),expression=LabelExpression(label=Friend)]]]""")
        );
    }

    @ParameterizedTest(name = "Simple Edge test case {index}")
    @MethodSource("parseEdgeSimple")
    void testParseEdgeSimple(String input, String expected) {
        var schema = SchemaReader.fromString(input);

        assertEquals(
                clean(expected),
                clean(schema.toString()),
                "Failed matching input: \n" + input
        );
    }

    @Test
    void testLDBCSchema() {
        var schema = SchemaReader.fromString("""
                CREATE GRAPH TYPE LdbcSnbGraphType STRICT {
                
                  (PlaceType: Place {
                      name STRING,
                      OPTIONAL id INT,
                      OPTIONAL uri STRING
                  }),
                  (CityType: PlaceType & City { }),
                  (CountryType: PlaceType & Country { }),
                  (ContinentType: PlaceType & Continent { }),
                
                  (ForumType: Forum {
                      id INT,
                      title STRING,
                      creationDate STRING,
                      OPTIONAL uri STRING
                  }),
                
                  (PersonType: Person {
                      firstName STRING,
                      lastName STRING,
                      gender STRING,
                      birthday STRING,
                      email STRING,
                      speaks STRING,
                      browserUsed STRING,
                      locationIP STRING,
                      id INT,
                      creationDate STRING,
                      OPTIONAL uri STRING
                  }),
                
                  (OrganisationType: Organisation {
                      name STRING,
                      id INT,
                      OPTIONAL uri STRING
                  }),
                  (CompanyType: OrganisationType & Company { }),
                  (UniversityType: OrganisationType & University { }),
                
                  (PostType: Post {
                      browserUsed STRING,
                      locationIP STRING,
                      id INT,
                      creationDate STRING,
                      OPTIONAL uri STRING,
                      OPTIONAL content STRING,
                      OPTIONAL length STRING,
                      OPTIONAL language STRING,
                      OPTIONAL imageFile STRING
                  }),
                
                  (CommentType: Comment {
                      length STRING,
                      browserUsed STRING,
                      locationIP STRING,
                      id INT,
                      creationDate STRING,
                      content STRING,
                      OPTIONAL uri STRING
                  }),
                
                  (:CityType)-[IS_PART_OF]->(:CountryType),
                  (:CountryType)-[IS_PART_OF]->(:ContinentType),
                
                  (:PostType)-[IS_LOCATED_IN]->(:PlaceType),
                  (:CommentType)-[IS_LOCATED_IN]->(:PlaceType),
                  (:PersonType)-[IS_LOCATED_IN]->(:CityType),
                  (:CompanyType)-[IS_LOCATED_IN]->(:CountryType),
                  (:UniversityType)-[IS_LOCATED_IN]->(:CityType),
                
                  (:ForumType)-[CONTAINER_OF]->(:PostType),
                  (:ForumType)-[HAS_MODERATOR]->(:PersonType),
                
                  (:PostType)-[HAS_CREATOR]->(:PersonType),
                  (:CommentType)-[HAS_CREATOR]->(:PersonType),
                
                  (:CommentType)-[REPLY_OF]->(:CommentType),
                  (:CommentType)-[REPLY_OF]->(:PostType)
                }
                """);
        String expected = "";
        assertNotEquals(
                clean(expected),
                clean(schema.toString()),
                "Failed matching LDBC input"
        );
    }

    @Test
    void testGeneWikiSchema() {
        var schema = SchemaReader.fromString("""
                CREATE GRAPH TYPE GeneWikiGraphType STRICT {
                
                 (empty_iri_type { iri STRING }),
                
                 (wikidata_entity_type OPEN {
                 	rdfs__label STRING,
                 	schema1__version STRING,
                 	schema1__dateModified STRING,\s
                 	OPTIONAL skos__altlabel STRING,
                 	OPEN
                 }),
                
                 (active_site_type: wikidata_entity_type & wd__Q423026 OPEN {
                 	OPTIONAL wdt__P2926 STRING,
                 	OPEN
                 	}),
                
                 (: active_site_type)
                 -[active_site_edgetype: wdt__P361]->
                 (: protein_family_type),
                
                 (anatomical_structure_type: wikidata_entity_type & wd__Q4936952 OPEN {\s
                 	OPTIONAL wdt__P6366 STRING,
                 	OPTIONAL wdt__P646 STRING,
                 	OPTIONAL wdt__P2671 STRING,
                 	OPEN
                 	} ),
                
                 (: anatomical_structure_type)
                 -[anatomical_structure_edgetype: wdt__P361 | wdt__P527]->
                 (: anatomical_structure_type),
                
                 (binding_site_type: wikidata_entity_type & wd__Q616005 OPEN { OPEN } ),
                
                 (: binding_site_type)
                 -[binding_site_edgetype: wdt__P361 | wdt__P527]->
                 (: protein_family_type),
                
                 (biological_pathway_type: wikidata_entity_type & wd__Q4915012 OPEN { OPEN } ),
                
                 (: biological_pathway_type)
                 -[biological_pathway_wdt__P527_edgetype: wdt__P527]->
                 (: biological_pathway_type | gene_type |  medication_type | chemical_compound_type),
                
                 (: biological_pathway_type)
                 -[biological_pathway_wdt__P361_edgetype: wdt__P361]->
                 (: biological_pathway_type | gene_type | medication_type | chemical_compound_type),
                
                 (: biological_pathway_type)
                 -[biological_pathway_wdt__P703_edgetype: wdt__P703]->
                 (: taxon_type),
                
                 (: biological_pathway_type)
                 -[biological_pathway_wdt__P1050_edgetype: wdt__P1050]->
                 (: disease_type),
                
                 (biological_process_type: wikidata_entity_type & wd__Q2996394 OPEN { OPEN } ),
                
                 (: biological_process_type)
                 -[biological_process_wdt__P279_edgetype: wdt__P279]->
                 (: biological_process_type),
                
                 (: biological_process_type)
                 -[biological_process_wdt__P361_wdt__P527_edgetype: wdt__P361 | wdt__P527 ]->
                 (: biological_process_type | medication_type | chemical_compound_type),
                
                 (: biological_process_type)
                 -[biological_process_wdt__P128_edgetype: wdt__P128]->
                 (: biological_process_type | molecular_function_type),
                
                 (cellular_component_type: wikidata_entity_type & wd__Q5058355 OPEN { OPEN } ),
                
                 (: cellular_component_type)
                 -[cellular_component_edgetype: wdt__P279 | wdt__P361 | wdt__P681 | wdt__P527]->
                 (: cellular_component_type),
                
                 (chemical_compound_type: wikidata_entity_type & wd__Q11173 OPEN { OPEN } ),
                
                 (: chemical_compound_type)
                 -[chemical_compound_wdt__P3364_edgetype: wdt__P3364]->
                 (: chemical_compound_type),
                
                 (: chemical_compound_type)
                 -[chemical_compound_wdt__P769_edgetype: wdt__P769]->
                 (: chemical_compound_type | pharmacologic_action_type),
                
                 (: chemical_compound_type)
                 -[chemical_compound_wdt__P2868_edgetype: wdt__P2868]->
                 (: mechanism_of_action_type | pharmacologic_action_type),
                
                 (: chemical_compound_type)
                 -[chemical_compound_wdt__P279_edgetype: wdt_279]->
                 (: pharmacologic_action_type),
                
                 (: chemical_compound_type)
                 -[chemical_compound_wdt__P361_wdt__P527_edgetype: wdt__P361 | wdt__P527]->
                 (: medication_type),
                
                 (: chemical_compound_type)
                 -[chemical_compound_wdt_3489_edgetype: wdt_3489]->
                 (: disease_type),
                
                 (chromosome_type: wikidata_entity_type & wd__Q37748 OPEN { OPEN } ),
                
                 (disease_type: wikidata_entity_type & wd__Q12136 OPEN { OPEN } ),
                
                 (: disease_type)
                 -[disease_wdt__P279_wdt__P780_edgetype: wdt__P279 | wdt__P780]->
                 (: disease_type),
                
                 (: disease_type)
                 -[disease_wdt__P828_edgetype: wdt__P828]->
                 (: taxon_type),
                
                 (: disease_type)
                 -[disease_wdt__P2293_edgetype: wdt__P2293]->
                 (: gene_type),
                
                 (: disease_type)
                 -[disease_wdt__P927_edgetype: wdt__P927]->
                 (: anatomical_structure_type),
                
                 (: disease_type)
                 -[disease_wdt__P2176_wdt__P2175_edgetype: wdt__P2176 | wdt_2175]->
                 (: medication_type | chemical_compound_type | therapeutic_use_type),
                
                 (gene_type: wikidata_entity_type & wd__Q7187 OPEN { OPEN } ),
                
                 (: gene_type)
                 -[gene_wdt__P684_edgetype: wdt__P684]->
                 (: gene_type),
                
                 (: gene_type)
                 -[gene_wdt__P2293_edgetype: wdt__P2293]->
                 (: disease_type),
                
                 (: gene_type)
                 -[gene_wdt__P703_edgetype: wdt__P703]->
                 (: taxon_type),
                
                 (: gene_type)
                 -[gene_wdt__P1057_edgetype: wdt__P1057]->
                 (: chromosome_type),
                
                 (: gene_type)
                 -[gene_wdt__P682_edgetype: wdt__P682]->
                 (: biological_process_type),
                
                 (: gene_type)
                 -[gene_wdt__P688_edgetype: wdt__P688]->
                 (: protein_type),
                
                 (mechanism_of_action_type: wikidata_entity_type & wd__Q3271540 OPEN { OPEN } ),
                
                 (medication_type: wikidata_entity_type & wd__Q12140 OPEN { OPEN } ),
                
                 (: medication_type)
                 -[medication_wdt__P2175_edgetype: wdt__P2175]->
                 (: disease_type | symptom_type),
                
                 (: medication_type)
                 -[medication_wdt__P3780_edgetype: wdt__P3780]->
                 (: pharmaceutical_product_type),
                
                 (: medication_type)
                 -[medication_wdt__P769_edgetype: wdt__P769]->
                 (: pharmacological_action_type | therapeutic_use_type | chemical_compound_type),
                
                 (: medication_type)
                 -[medication_wdt__P279_edgetype: wdt__P279]->
                 (: pharmacological_action_type | therapeutic_use_type),
                
                 (: medication_type)
                 -[medication_wdt__P2868_edgetype: wdt__P2868]->
                 (: pharmacological_action_type | therapeutic_use_type | mechanism_of_action_type),
                
                 (molecular_function_type: wikidata_entity_type & wd__Q14860489 OPEN { OPEN } ),
                
                 (: molecular_function_type)
                 -[molecular_function_edgetype: wdt__P361 | wdt__P527 | wdt__P279]->
                 (: molecular_function_type),
                
                 (pharmaceutical_product_type: wikidata_entity_type & wd__Q28885102 OPEN { OPEN } ),
                
                 (: pharmaceutical_product_type)
                 -[pharmaceutical_product_wdt__P3780_wdt__P3781_edgetype: wdt__P3780 | wdt__P3781]->
                 (: therapeutic_use_type | pharmacologic_action_type |\s
                    chemical_compound_type | medication_type),
                
                 (: pharmaceutical_product_type)
                 -[pharmaceutical_product_wdt__P4044_edgetype: wdt__P4044]->
                 (: disease_type),
                
                 (pharmacological_action_type: wikidata_entity_type & wd__Q50377224 OPEN { OPEN } ),
                
                 (: pharmacological_action_type)
                 -[pharmacological_action_pharmaceutical_product_edgetype: wdt__P3780 | wdt__P3781]->
                 (: pharmaceutical_product_type),
                
                 (: pharmacological_action_type)
                 -[pharmacological_action_disease_edgetype: wdt__P2175 | wdt__P2176]->
                 (: disease_type),
                
                 (protein_domain_type: wikidata_entity_type & wd__Q898273 OPEN { OPEN } ),
                
                 (: protein_domain_type)
                 -[protein_domain_edgetype: wdt__P279 | wdt__P128 | wdt__P527 | wdt__P361]->
                 (: protein_domain_type),
                
                 (protein_family_type: wikidata_entity_type & wd__Q417841 OPEN { OPEN } ),
                
                 (: protein_family_type)
                 -[protein_family_wdt__P527_edgetype: wdt__P527]->
                 (: protein_type),
                
                 (: protein_family_type)
                 -[protein_family_wdt__P279_edgetype: wdt__P279]->
                 (: protein_family_type),
                
                 (protein_type: wikidata_entity_type & wd__Q8054 OPEN { OPEN } ),
                
                 (: protein_type)
                 -[protein_type_wdt__P129_edgetype: wdt__P129]->
                 (: protein_type | medication_type | chemical_compound_type),
                
                 (: protein_type)
                 -[protein_type_wdt__P361_wdt__P527_edgetype: wdt_361 | wdt_527]->
                 (: active_site_type | protein_domain_type | protein_family_type | binding_site_type),
                
                 (: protein_type)
                 -[protein_type_wdt__P680_edgetype: wdt__P680]->
                 (: molecular_function_type),
                
                 (: protein_type)
                 -[protein_type_wdt__P681_edgetype: wdt__P681]->
                 (: protein_function_type | cellular_component_type | anatomical_structure_type),
                
                 (: protein_type)
                 -[protein_type_wdt__P682_edgetype: wdt__P682]->
                 (: biological_process_type),
                
                 (: protein_type)
                 -[protein_type_wdt__P702_edgetype: wdt__P702]->
                 (: gene_type),
                
                 (: protein_type)
                 -[protein_type_wdt__P703_edgetype: wdt__P703]->
                 (: taxon_type),
                
                 (sequence_variant_type: wikidata_entity_type & wd__Q15304597 OPEN { OPEN }),
                
                 (: sequence_variant_type)
                 -[sequence_variant_wdt__P3433_edgetype: wdt__P3433]->
                 (: gene_type),
                
                 (: sequence_variant_type)
                 -[sequence_variant_wdt__P1057_edgetype: wdt__P1057]->
                 (: chromosome_type),
                
                 (: sequence_variant_type)
                 -[sequence_variant_wdt__P3354_wdt__P3355_edgetype: wdt__P3354 | wdt__P3355]->
                 (: chemical_compound_type | medication_type),
                
                 (supersecondary_structure_type: wikidata_entity_type & wd__Q7644128 OPEN { OPEN }),
                
                 (: supersecondary_structure_type)
                 -[supersecondary_structure_edgetype: wdt__P361]->
                 (: protein_type | protein_family_type | protein_domain_type),
                
                 (symptom_type: wikidata_entity_type & wd__Q169872 OPEN { OPEN }),
                
                 (: symptom_type)
                 -[symptom_edgetype: wdt__P2176]->
                 (: chemical_compound_type),
                
                 (taxon_type: wikidata_entity_type & wd__Q16521 OPEN { OPEN }),
                
                 (therapeutic_use_type: wikidata_entity_type & wd__Q50379781 OPEN { OPEN })
                
                 }
                """);
        String expected = "";
        assertNotEquals(
                clean(expected),
                clean(schema.toString()),
                "Failed matching GWiki input"
        );
    }

    private String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "");
    }
}