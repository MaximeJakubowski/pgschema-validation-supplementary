package pgschema.validation.matching.formula.node;

import lombok.Data;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.variables.BoolVar;
import pgschema.validation.schema.NodeType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
public class FormulaVariables {
    final Map<NodeType, List<BoolVar>> nodeTypeToVar = new HashMap<>();
    final Map<String, List<BoolVar>> propertyToNodeTypeVarCoveringIt = new HashMap<>();
    final Map<String, List<BoolVar>> labelToVariablesFulfillingThem = new HashMap<>();
    final Map<BoolVar, List<BoolVar>> nodeTypeVarToParentVar = new HashMap<>(); // these are all parents our node type might have
    final Model formulaModel;

    public FormulaVariables() {
        this.formulaModel = new Model();
    }

    public FormulaVariables(Model model) {
        this.formulaModel = model;
    }
}
