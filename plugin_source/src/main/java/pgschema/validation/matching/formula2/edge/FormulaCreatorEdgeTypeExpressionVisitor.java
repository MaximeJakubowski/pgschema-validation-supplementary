package pgschema.validation.matching.formula2.edge;

import lombok.Getter;
import org.chocosolver.solver.variables.IntVar;
import pgschema.validation.matching.formula2.node.FormulaCreatorNodeTypeExpressionVisitor;
import pgschema.validation.schema.Edge;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.expression.*;

import java.util.*;

public class FormulaCreatorEdgeTypeExpressionVisitor implements EdgeTypeExpressionVisitor<Void> {
    @Getter
    private final FormulaVariables variables;
    private final Edge edge;
    private final short numPathsToCreateEdge;
    private final short numPathsToCreateLeftEndpoint;
    private final short numPathsToCreateRightEndpoint;

    @Getter
    private final FormulaCreatorNodeTypeExpressionVisitor leftEndpointVisitor;

    @Getter
    private final FormulaCreatorNodeTypeExpressionVisitor rightEndpointVisitor;
    private IntVar currentParent;


    public FormulaCreatorEdgeTypeExpressionVisitor(
            short numPathsToCreateEdge,
            short numPathsToCreateLeftEndpoint,
            short numPathsToCreateRightEndpoint,
            Edge edge
    ) {
        this.edge = edge;
        this.numPathsToCreateEdge = numPathsToCreateEdge;
        this.numPathsToCreateLeftEndpoint = numPathsToCreateLeftEndpoint;
        this.numPathsToCreateRightEndpoint = numPathsToCreateRightEndpoint;
        this.variables = new FormulaVariables();
        this.leftEndpointVisitor = new FormulaCreatorNodeTypeExpressionVisitor(
                this.numPathsToCreateLeftEndpoint,
                edge.getLeftNode(),
                variables.getFormulaModel()
        );
        this.rightEndpointVisitor = new FormulaCreatorNodeTypeExpressionVisitor(
                this.numPathsToCreateRightEndpoint,
                edge.getRightNode(),
                variables.getFormulaModel()
        );
    }


    private short getNumPathsAll() {
        return (short) (numPathsToCreateEdge + numPathsToCreateLeftEndpoint + numPathsToCreateRightEndpoint);
    }

    public void visitEdgeType(EdgeType edgeType) {
        var formulaVariables = getVariables();
        formulaVariables.getEdgeTypeToVar().putIfAbsent(
                edgeType,
                formulaVariables.getFormulaModel().intVar(1)
        );
        setCurrentParentsToEdgeTypeVariable(edgeType);
        addLabelPropertySpecToFormula(edgeType);
        edgeType.expression().visit(this);

        leftEndpointVisitor.setCurrentParent(formulaVariables.edgeTypeToVar.get(edgeType));
        edgeType.endpoint1Expr().visit(leftEndpointVisitor);

        rightEndpointVisitor.setCurrentParent(formulaVariables.edgeTypeToVar.get(edgeType));
        edgeType.endpoint2Expr().visit(rightEndpointVisitor);
    }

    private void setCurrentParentsToEdgeTypeVariable(EdgeType edgeType) {
        var formulaVariables = this.getVariables();
        currentParent = formulaVariables.edgeTypeToVar.get(edgeType);
    }

    private void addLabelPropertySpecToFormula(EdgeType edgeType) {
        var labelPropertySpec = edgeType.labelPropertySpec();
        var edgeTypeVar = this.getVariables().getEdgeTypeToVar().get(edgeType);
        var formulaVars = this.getVariables();
        for (var prop : edge.getProperties().keySet()) {
            if (labelPropertySpec.arePropertiesOpen()
                    || labelPropertySpec.properties().containsKey(prop)) {
                formulaVars.getPropertyToEdgeTypeVarCoveringIt().compute(
                        prop,
                        (prop_, prevVars) -> {
                            if (Objects.isNull(prevVars)) {
                                prevVars = new ArrayList<>();
                            }
                            prevVars.add(edgeTypeVar);
                            return prevVars;
                        }
                );
            }
        }

        if (labelPropertySpec.areLabelsOpen()) {
            edge.getLabels().forEach(
                    label -> formulaVars.getLabelToVariablesFulfillingThem().compute(
                            label,
                            (label_, prevVars) -> {
                                if (Objects.isNull(prevVars)) {
                                    prevVars = new ArrayList<>();
                                }
                                prevVars.add(edgeTypeVar);
                                return prevVars;
                            }
                    )
            );
        }

    }

    // TODO: this code is literally copy-pasted from node type visitor...
    @Override
    public Void visitAndExpression(AndExpression<EdgeType> e) {
        var model = getVariables().getFormulaModel();
        var numPathsToCreate = getNumPathsAll();
        var newParentLeft = model.intVar(0, numPathsToCreate);
        var newParentRight = model.intVar(0, numPathsToCreate);

        model.arithm(newParentLeft, "<=", currentParent).post();
        model.arithm(newParentRight, "<=", currentParent).post();

        currentParent = newParentLeft;
        e.getExp1().visit(this);
        currentParent = newParentRight;
        e.getExp2().visit(this);

        return null;
    }

    @Override
    public Void visitEmptyExpression(EmptyExpression e) {
        return null;
    }

    // TODO: so much duplicated code from node type visitor...
    @Override
    public Void visitXorExpression(XorExpression<EdgeType> e) {
        var numPathsToCreate = getNumPathsAll();
        var model = getVariables().getFormulaModel();
        var newParentLeft = model.intVar(0, numPathsToCreate);
        var newParentRight = model.intVar(0, numPathsToCreate);

        model.sum(new IntVar[]{newParentLeft, newParentRight}, "<=", currentParent).post();

        currentParent = newParentLeft;
        e.getExp1().visit(this);
        currentParent = newParentRight;
        e.getExp2().visit(this);

        return null;
    }

    @Override
    public Void visitLabelExpression(LabelExpression<EdgeType> e) {
        getVariables().getLabelToVariablesFulfillingThem().computeIfAbsent(
                e.getLabel(),
                label -> new ArrayList<>()
        ).add(
                currentParent
        );
        return null;
    }

    @Override
    public Void visitPointerExpression(PointerExpression<EdgeType> e) {
        var edgeType = e.getPointee();
        var formulaVariables = getVariables();
        var numPathsToCreate = getNumPathsAll();
        var model = formulaVariables.getFormulaModel();

        var edgeTypeVar = formulaVariables.getEdgeTypeToVar().computeIfAbsent(
                edgeType,
                (ignored) -> model.intVar(0, numPathsToCreate)
        );

        // add current parents to this edge type's parents
        formulaVariables.getEdgeTypeVarToParentVar().computeIfAbsent(
                edgeTypeVar,
                ignored -> new ArrayList<>()
        ).add(currentParent);

        return null;
    }
}
