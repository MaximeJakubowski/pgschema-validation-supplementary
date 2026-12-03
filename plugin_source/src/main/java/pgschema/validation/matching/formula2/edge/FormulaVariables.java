package pgschema.validation.matching.formula2.edge;

import lombok.Data;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.variables.BoolVar;
import org.chocosolver.solver.variables.IntVar;
import pgschema.validation.schema.EdgeType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
public class FormulaVariables {
    final Map<EdgeType, IntVar> edgeTypeToVar = new HashMap<>();
    final Map<String, List<IntVar>> propertyToEdgeTypeVarCoveringIt = new HashMap<>();
    final Map<String, List<IntVar>> labelToVariablesFulfillingThem = new HashMap<>();
    final Map<IntVar, List<IntVar>> edgeTypeVarToParentVar = new HashMap<>(); // these are all parents our node type might have
    final Model formulaModel = new Model();
}
