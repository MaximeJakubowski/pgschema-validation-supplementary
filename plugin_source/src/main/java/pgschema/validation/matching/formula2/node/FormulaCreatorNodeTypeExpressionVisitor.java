package pgschema.validation.matching.formula2.node;

import lombok.Getter;
import lombok.Setter;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.variables.IntVar;
import pgschema.validation.schema.Node;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

import java.util.*;

public class FormulaCreatorNodeTypeExpressionVisitor implements NodeTypeExpressionVisitor<Void> {
    @Getter
    private final FormulaVariables variables;
    private final Node node;
    // TODO: separate constants from iteration state
    @Setter
    private IntVar currentParent;
    private final short numPathsToCreate;

    public FormulaCreatorNodeTypeExpressionVisitor(short numPathsToCreate,
                                                   Node node) {
        this.node = node;
        this.numPathsToCreate = numPathsToCreate;
        this.variables = new FormulaVariables();
    }

    public FormulaCreatorNodeTypeExpressionVisitor(short numPathsToCreate,
                                                   Node node,
                                                   Model model) {
        this.node = node;
        this.numPathsToCreate = numPathsToCreate;
        this.variables = new FormulaVariables(model);
    }

    public void visitNodeType(NodeType nodeType) {
        this.getVariables().getNodeTypeToNumPathsVar().putIfAbsent(
                nodeType,
                getVariables().getFormulaModel().intVar(1)
        );
        setCurrentParentsToNodeTypeVariable(nodeType);
        addLabelPropertySpecToFormula(nodeType);
        nodeType.expression().visit(this);
    }

    private void addLabelPropertySpecToFormula(NodeType nodeType) {
        var labelPropertySpec = nodeType.labelPropertySpec();
        var formulaVars = getVariables();
        var nodeTypeVar = formulaVars.getNodeTypeToNumPathsVar().get(nodeType);
        for (var prop : node.getProperties().keySet()) {
            if (labelPropertySpec.arePropertiesOpen()
                    || labelPropertySpec.properties().containsKey(prop)) {
                formulaVars.getPropertyToNodeTypeVarCoveringIt().compute(
                        prop,
                        (prop_, prevVars) -> {
                            if (Objects.isNull(prevVars)) {
                                prevVars = new ArrayList<>();
                            }
                            prevVars.add(nodeTypeVar);
                            return prevVars;
                        }
                );
            }
        }

        if (labelPropertySpec.areLabelsOpen()) {
            node.getLabels().forEach(
                    label -> formulaVars.getLabelToVariablesFulfillingThem().compute(
                            label,
                            (label_, prevVars) -> {
                                if (Objects.isNull(prevVars)) {
                                    prevVars = new ArrayList<>();
                                }
                                prevVars.add(nodeTypeVar);
                                return prevVars;
                            }
                    )
            );
        }

    }

    private void setCurrentParentsToNodeTypeVariable(NodeType nodeType) {
        var formulaVariables = this.getVariables();
        currentParent = formulaVariables.getNodeTypeToNumPathsVar().get(nodeType);
    }

    @Override
    public Void visitAndExpression(AndExpression<NodeType> e) {
        var model = getVariables().getFormulaModel();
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

    @Override
    public Void visitXorExpression(XorExpression<NodeType> e) {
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
    public Void visitLabelExpression(LabelExpression<NodeType> e) {
        getVariables().getLabelToVariablesFulfillingThem().computeIfAbsent(
                e.getLabel(),
                label -> new ArrayList<>()
        ).add(
                currentParent
        );
        return null;
    }

    @Override
    public Void visitPointerExpression(PointerExpression<NodeType> e) {
        var nodeType = e.getPointee();
        var formulaVariables = getVariables();
        var model = formulaVariables.getFormulaModel();

        var nodeTypeVar = formulaVariables.getNodeTypeToNumPathsVar().computeIfAbsent(
                nodeType,
                (ignored) -> model.intVar(0, numPathsToCreate)
        );

        // add current parent to this node type's parents
        formulaVariables.getNodeTypeVarToParentVar().computeIfAbsent(
                nodeTypeVar,
                nodeTypeVar1 -> new ArrayList<>()
        ).add(currentParent);

        return null;
    }
}
