package pgschema.validation.matching.formula2.node;

import lombok.Data;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.variables.BoolVar;
import org.chocosolver.solver.variables.IntVar;
import pgschema.validation.schema.NodeType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
public class FormulaVariables {
    final Map<NodeType, IntVar> nodeTypeToNumPathsVar = new HashMap<>();
    final Map<String, List<IntVar>> propertyToNodeTypeVarCoveringIt = new HashMap<>();
    final Map<String, List<IntVar>> labelToVariablesFulfillingThem = new HashMap<>();
    final Map<IntVar, List<IntVar>> nodeTypeVarToParentVar = new HashMap<>(); // these are all parents our node type might have
    final Model formulaModel;

    public FormulaVariables() {
        this.formulaModel = new Model();
    }

    public FormulaVariables(Model model) {
        this.formulaModel = model;
    }
}
