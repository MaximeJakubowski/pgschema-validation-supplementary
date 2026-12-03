package pgschema.validation.matching.formula2.edge;

import org.chocosolver.solver.Model;
import org.chocosolver.solver.constraints.nary.cnf.LogOp;
import org.chocosolver.solver.variables.IntVar;
import pgschema.validation.schema.Edge;
import pgschema.validation.schema.Node;

import java.util.Objects;

public class ModelBuilder {
    private Model model;
    private Edge edge;
    private boolean isFalseModel = false;

    public ModelBuilder(Model model,
                        Edge edge) {
        this.model = model;
        this.edge = edge;
    }

    private ModelBuilder addNodeTypeVariables(pgschema.validation.matching.formula2.node.FormulaVariables formulaVariables,
                                              Node node) {
        if (isFalseModel) {
            return this;
        }

        for (var prop : node.getProperties().keySet()) {
            var coveringVars = formulaVariables.getPropertyToNodeTypeVarCoveringIt().get(prop);
            if (Objects.isNull(coveringVars) || coveringVars.isEmpty()) {
                isFalseModel = true;
                return this;
            }
            model.sum(coveringVars.toArray(IntVar[]::new), ">=", 1).post();
        }

        // add labels from the node to the formula
        for (var label : node.getLabels()) {
            var coveringVars = formulaVariables.getLabelToVariablesFulfillingThem().get(label);
            if (Objects.isNull(coveringVars) || coveringVars.isEmpty()) {
                isFalseModel = true;
                return this;
            }
            model.sum(coveringVars.toArray(IntVar[]::new), ">=", 1).post();
        }

        // add son -> parent implications
        // TODO: if we were creating this for a different node type that we ran the visitor on
        // we'd have to add only the parent vars for not that node type
        // and exclude all other roots than ours from the formula (set them to false)
        formulaVariables.getNodeTypeVarToParentVar().forEach(
                (nodeTypeVar, parentVars) -> {
                    model.sum(parentVars.toArray(IntVar[]::new), ">=", nodeTypeVar).post();
                }
        );

        return this;
    }

    public ModelBuilder addLeftNodeTypeVariables(
            pgschema.validation.matching.formula2.node.FormulaVariables formulaVariables
    ) {
        return addNodeTypeVariables(formulaVariables,
                edge.getLeftNode()
        );
    }

    public ModelBuilder addRightNodeTypeVariables(
            pgschema.validation.matching.formula2.node.FormulaVariables formulaVariables
    ) {
        return addNodeTypeVariables(formulaVariables,
                edge.getRightNode()
        );
    }

    public ModelBuilder addEdgeTypeVariables(
            FormulaVariables formulaVariables
    ) {
        if (isFalseModel) {
            return this;
        }

        for (var prop : edge.getProperties().keySet()) {
            var coveringVars = formulaVariables.getPropertyToEdgeTypeVarCoveringIt().get(prop);
            if (Objects.isNull(coveringVars) || coveringVars.isEmpty()) {
                isFalseModel = true;
                return this;
            }
            model.sum(coveringVars.toArray(IntVar[]::new), ">=", 1).post();
        }

        // add labels from the node to the formula
        for (var label : edge.getLabels()) {
            var coveringVars = formulaVariables.getLabelToVariablesFulfillingThem().get(label);
            if (Objects.isNull(coveringVars) || coveringVars.isEmpty()) {
                isFalseModel = true;
                return this;
            }
            model.sum(coveringVars.toArray(IntVar[]::new), ">=", 1).post();
        }

        // add son -> parent implications
        // TODO: if we were creating this for a different node type that we ran the visitor on
        // we'd have to add only the parent vars for not that node type
        // and exclude all other roots than ours from the formula (set them to false)
        formulaVariables.getEdgeTypeVarToParentVar().forEach(
                (edgeTypeVar, parentVars) -> {
                    model.sum(parentVars.toArray(IntVar[]::new), ">=", edgeTypeVar).post();
                }
        );

        return this;
    }

    public Model build() {
        if (isFalseModel) {
            return createFalseModel();
        }
        return model;
    }

    private static Model createFalseModel() {
        final Model falseModel = new Model();
        var x = falseModel.boolVar();
        falseModel.addClauses(
                LogOp.xor(
                        x,
                        x
                )
        );
        return falseModel;
    }
}
