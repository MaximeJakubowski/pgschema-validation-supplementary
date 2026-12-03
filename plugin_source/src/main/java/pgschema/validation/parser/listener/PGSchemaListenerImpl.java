package pgschema.validation.parser.listener;

import lombok.Getter;
import org.antlr.v4.runtime.tree.TerminalNode;
import pgschema.validation.schema.ListPropertyType;
import pgschema.validation.parser.antlr4.PGSchemaBaseListener;
import pgschema.validation.parser.antlr4.PGSchemaParser;
import pgschema.validation.parser.listener.expression.ExprOperator;
import pgschema.validation.parser.listener.expression.ExprPartBuilder;
import pgschema.validation.parser.listener.type.EdgeTypePart;
import pgschema.validation.parser.listener.type.NodeTypePart;
import pgschema.validation.schema.*;

import java.util.*;

@Getter
public class PGSchemaListenerImpl extends PGSchemaBaseListener {
    private EdgeTypePart currentET; // If we're building an edge type
    private NodeTypePart currentNT; // If we're building a node type

    private ExprPartBuilder<NodeType> currentNodeExprBuilder;
    private ExprPartBuilder<EdgeType> currentEdgeExprBuilder;

    TypeContext tContext; // We're currently building a node, edge or endpoint of an edge

    // In the end, we have sets of node and edge types
    private final Set<NodeTypePart> nodeTypeSet;
    private final Set<EdgeTypePart> edgeTypeSet;

    public PGSchemaListenerImpl() {
        nodeTypeSet = new HashSet<>();
        edgeTypeSet = new HashSet<>();
        currentET = null;
        currentNT = null;

        tContext = TypeContext.INIT;
    }

    public Schema getSchema() {
        List<NodeTypePart> topologicalNodeOrder = DependencySolver.topologicalSort(nodeTypeSet);
        List<EdgeTypePart> topologicalEdgeOrder = DependencySolver.topologicalSort(edgeTypeSet);

        Set<NodeType> allNodeTypes = new HashSet<>();
        Set<EdgeType> allEdgeTypes = new HashSet<>();

        // first we must handle the nodes (edges depend on them)
        for (NodeTypePart pNode : topologicalNodeOrder) {
            allNodeTypes.add(pNode.toNodeType(allNodeTypes));
        }

        // then we handle the edges
        for (EdgeTypePart pEdge : topologicalEdgeOrder) {
            allEdgeTypes.add(pEdge.toEdgeType(allNodeTypes, allEdgeTypes));
        }

        return new Schema(allNodeTypes, allEdgeTypes);
    }

    @Override
    public void enterNodeType(PGSchemaParser.NodeTypeContext ctx) {
        tContext = TypeContext.NODE;

        currentNodeExprBuilder = new ExprPartBuilder<>();

        currentNT = new NodeTypePart();
        currentNT.name = ctx.typeName().getText();
    }

    @Override
    public void exitNodeType(PGSchemaParser.NodeTypeContext ctx) {
        currentNT.partialExpression = currentNodeExprBuilder.getPartialExpression();

        nodeTypeSet.add(currentNT);
    }

    @Override
    public void exitEdgeType(PGSchemaParser.EdgeTypeContext ctx) {
        edgeTypeSet.add(currentET);
    }

    @Override
    public void enterEdgeType(PGSchemaParser.EdgeTypeContext ctx) {
        currentET = new EdgeTypePart();
        currentET.name = ctx.middleType().typeName().getText();
    }

    @Override
    public void exitEndpointType(PGSchemaParser.EndpointTypeContext ctx) {
        if (tContext == TypeContext.ENDPOINT1) {
            currentET.nodeType1.partialExpression = currentNodeExprBuilder.getPartialExpression();
        } else if (tContext == TypeContext.ENDPOINT2) {
            currentET.nodeType2.partialExpression = currentNodeExprBuilder.getPartialExpression();
        }
    }

    @Override
    public void enterEndpointType(PGSchemaParser.EndpointTypeContext ctx) {
        currentNodeExprBuilder = new ExprPartBuilder<>();

        if (currentET.nodeType1 == null) {
            tContext = TypeContext.ENDPOINT1;
            currentET.nodeType1 = new NodeTypePart();
        } else {
            tContext = TypeContext.ENDPOINT2;
            currentET.nodeType2 = new NodeTypePart();
        }
    }

    @Override
    public void exitMiddleType(PGSchemaParser.MiddleTypeContext ctx) {
        currentET.partialExpression = currentEdgeExprBuilder.getPartialExpression();
    }

    @Override
    public void enterMiddleType(PGSchemaParser.MiddleTypeContext ctx) {
        currentEdgeExprBuilder = new ExprPartBuilder<>();
        tContext = TypeContext.MIDDLE;
    }

    @Override
    public void exitLabelSpec(PGSchemaParser.LabelSpecContext ctx) {
        if (ctx.label() != null) { // it is a simple label
            String rawValue = ctx.label().getText();
            String value = rawValue.length() > 1 && rawValue.startsWith("\"") && rawValue.endsWith("\"")
                    ? rawValue.substring(1, rawValue.length() - 1)
                    : rawValue;
            if (tContext != TypeContext.MIDDLE) {
                currentNodeExprBuilder.addLabel(value);
            } else {
                currentEdgeExprBuilder.addLabel(value);
            }
        } else if (ctx.typeName() != null) {
            String value = ctx.typeName().getText();
            if (tContext != TypeContext.MIDDLE) {
                currentNodeExprBuilder.addRef(value);
            } else {
                currentEdgeExprBuilder.addRef(value);
            }
        } else if (ctx.children.get(1) instanceof TerminalNode) { // Meaning, there is an operator there, otherwise we
                                                                  // are in the case of parentheses
            String op = ctx.children.get(1).getText();
            if (tContext != TypeContext.MIDDLE) {
                currentNodeExprBuilder.addOperator(ExprOperator.fromSymbol(op));
            } else {
                currentEdgeExprBuilder.addOperator(ExprOperator.fromSymbol(op));
            }
        }
    }

    @Override
    public void enterProperty(PGSchemaParser.PropertyContext ctx) {
        String name = ctx.key().getText();
        PropertyType datatype;
        if (ctx.listPropertyType() != null) {
            SimplePropertyType itemtype = SimplePropertyType
                    .fromString(ctx.listPropertyType().propertyType().getText());
            datatype = new ListPropertyType(itemtype);
        } else {
            datatype = SimplePropertyType.fromString(ctx.propertyType().getText());
        }
        boolean optional = ctx.children.stream().anyMatch(child -> child.getText().equals("OPTIONAL"));

        Property constructedProp = new Property(name, datatype, optional);

        if (tContext == TypeContext.NODE) {
            currentNT.properties.put(name, constructedProp);
        } else if (tContext == TypeContext.ENDPOINT1) {
            currentET.nodeType1.properties.put(name, constructedProp);
        } else if (tContext == TypeContext.ENDPOINT2) {
            currentET.nodeType2.properties.put(name, constructedProp);
        } else if (tContext == TypeContext.MIDDLE) {
            currentET.properties.add(constructedProp);
        }
    }

    @Override
    public void enterLabelPropertySpec(PGSchemaParser.LabelPropertySpecContext ctx) {
        if (ctx.children != null) {
            if (ctx.children.stream().anyMatch(child -> child.getText().equals("OPEN"))) {
                if (tContext == TypeContext.NODE) {
                    currentNT.areLabelsOpen = true;
                } else if (tContext == TypeContext.ENDPOINT1) {
                    currentET.nodeType1.areLabelsOpen = true;
                } else if (tContext == TypeContext.ENDPOINT2) {
                    currentET.nodeType2.areLabelsOpen = true;
                } else if (tContext == TypeContext.MIDDLE) {
                    currentET.areMiddleLabelsOpen = true;
                }
            }
        }
    }

    @Override
    public void enterPropertySpec(PGSchemaParser.PropertySpecContext ctx) {
        if (ctx.children.stream().anyMatch(child -> child.getText().equals("OPEN"))) {
            if (tContext == TypeContext.NODE) {
                currentNT.arePropertiesOpen = true;
            } else if (tContext == TypeContext.ENDPOINT1) {
                currentET.nodeType1.arePropertiesOpen = true;
            } else if (tContext == TypeContext.ENDPOINT2) {
                currentET.nodeType2.arePropertiesOpen = true;
            } else if (tContext == TypeContext.MIDDLE) {
                currentET.areMiddlePropertiesOpen = true;
            }
        }
    }
}
