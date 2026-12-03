package pgschema.validation.matching.formula.edge;

import lombok.Data;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.variables.BoolVar;
import pgschema.validation.schema.EdgeType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
public class FormulaVariables {
    final Map<EdgeType, List<BoolVar>> edgeTypeToVar = new HashMap<>();
    final Map<String, List<BoolVar>> propertyToEdgeTypeVarCoveringIt = new HashMap<>();
    final Map<String, List<BoolVar>> labelToVariablesFulfillingThem = new HashMap<>();
    final Map<BoolVar, List<BoolVar>> edgeTypeVarToParentVar = new HashMap<>(); // these are all parents our node type might have
    final Model formulaModel = new Model();
}
