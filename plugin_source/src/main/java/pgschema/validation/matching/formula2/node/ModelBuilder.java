package pgschema.validation.matching.formula2.node;

import lombok.AllArgsConstructor;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.constraints.nary.cnf.LogOp;
import org.chocosolver.solver.variables.BoolVar;
import org.chocosolver.solver.variables.IntVar;
import pgschema.validation.schema.Node;

import java.util.Objects;

@AllArgsConstructor
class ModelBuilder {
    private final Node node;
    private final FormulaVariables formulaVariables;

    public Model buildModel() {
        var model = formulaVariables.formulaModel;
        // add properties from the node to the formula
        for (var prop : node.getProperties().keySet()) {
            var coveringVars = formulaVariables.propertyToNodeTypeVarCoveringIt.get(prop);
            if (Objects.isNull(coveringVars) || coveringVars.isEmpty()) {
                return createFalseModel();
            }
            model.sum(coveringVars.toArray(IntVar[]::new), ">=", 1).post();
        }

        // add labels from the node to the formula
        for (var label : node.getLabels()) {
            var coveringVars = formulaVariables.labelToVariablesFulfillingThem.get(label);
            if (Objects.isNull(coveringVars) || coveringVars.isEmpty()) {
                return createFalseModel();
            }
            model.sum(coveringVars.toArray(IntVar[]::new), ">=", 1).post();
        }

        // add son -> parent implications
        // TODO: if we were creating this for a different node type that we ran the
        // visitor on
        // we'd have to add only the parent vars for not that node type
        // and exclude all other roots than ours from the formula (set them to false)
        formulaVariables.nodeTypeVarToParentVar.forEach(
                (nodeTypeVar, parentVars) -> {
                    model.sum(parentVars.toArray(IntVar[]::new), ">=", nodeTypeVar).post();
                });

        return model;
    }

    private static Model createFalseModel() {
        final Model falseModel = new Model();
        var x = falseModel.boolVar();
        falseModel.addClauses(
                LogOp.xor(
                        x,
                        x));
        return falseModel;
    }
}
