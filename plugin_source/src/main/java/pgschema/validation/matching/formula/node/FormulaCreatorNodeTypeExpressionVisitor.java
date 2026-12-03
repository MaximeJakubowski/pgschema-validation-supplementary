package pgschema.validation.matching.formula.node;

import lombok.Getter;
import lombok.Setter;
import org.chocosolver.solver.Model;
import org.chocosolver.solver.constraints.nary.cnf.LogOp;
import org.chocosolver.solver.variables.BoolVar;
import pgschema.validation.schema.Node;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

import java.util.*;
import java.util.stream.IntStream;

public class FormulaCreatorNodeTypeExpressionVisitor implements NodeTypeExpressionVisitor<Void> {
    @Getter
    private final FormulaVariables variables;
    private final Node node;
    // TODO: separate constants from iteration state
    @Setter
    private List<BoolVar> currentParents;
    private final short numPathsToCreate;
    @Setter
    private List<BoolVar> currentPathPairIsTheSame;
    private final Map<NodeType, List<BoolVar>> nodeType2pathPairReachesItTheSame;

    public FormulaCreatorNodeTypeExpressionVisitor(short numPathsToCreate,
                                                   Node node) {
        this.node = node;
        this.numPathsToCreate = numPathsToCreate;
        this.nodeType2pathPairReachesItTheSame = new HashMap<>();
        this.variables = new FormulaVariables();
    }

    public FormulaCreatorNodeTypeExpressionVisitor(short numPathsToCreate,
                                                   Node node,
                                                   Model model) {
        this.node = node;
        this.numPathsToCreate = numPathsToCreate;
        this.nodeType2pathPairReachesItTheSame = new HashMap<>();
        this.variables = new FormulaVariables(model);
    }

    public void visitNodeType(NodeType nodeType) {
        this.getVariables().getNodeTypeToVar().putIfAbsent(
                nodeType,
                IntStream.range(0, numPathsToCreate)
                        .mapToObj(x -> this.getVariables().getFormulaModel().boolVar())
                        .toList()
        );
        setCurrentParentsToNodeTypeVariable(nodeType);
        setPathPairIsTheSameToNodeTypePathPairReachesTheSame(nodeType);
        addLabelPropertySpecToFormula(nodeType);
        nodeType.expression().visit(this);
    }

    private void addLabelPropertySpecToFormula(NodeType nodeType) {
        var labelPropertySpec = nodeType.labelPropertySpec();
        var nodeTypeVars = this.getVariables().getNodeTypeToVar().get(nodeType);
        var formulaVars = this.getVariables();
        for (var prop : node.getProperties().keySet()) {
            if (labelPropertySpec.arePropertiesOpen()
                    || labelPropertySpec.properties().containsKey(prop)) {
                formulaVars.getPropertyToNodeTypeVarCoveringIt().compute(
                        prop,
                        (prop_, prevVars) -> {
                            if (Objects.isNull(prevVars)) {
                                prevVars = new ArrayList<>();
                            }
                            prevVars.addAll(nodeTypeVars);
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
                                prevVars.addAll(nodeTypeVars);
                                return prevVars;
                            }
                    )
            );
        }

    }

    private void setCurrentParentsToNodeTypeVariable(NodeType nodeType) {
        var formulaVariables = this.getVariables();
        currentParents = formulaVariables.nodeTypeToVar.get(nodeType);
    }

    private void setPathPairIsTheSameToNodeTypePathPairReachesTheSame(NodeType nodeType) {
        this.currentPathPairIsTheSame = nodeType2pathPairReachesItTheSame.getOrDefault(
                nodeType,
                IntStream.range(0, numPathsToCreate * (numPathsToCreate - 1) / 2)
                        .mapToObj(x -> {
                            var variable = this.getVariables().getFormulaModel().boolVar();
                            this.getVariables().getFormulaModel().addClauseTrue(variable);
                            return variable;
                        })
                        .toList()
        );

    }

    @Override
    public Void visitAndExpression(AndExpression<NodeType> e) {
        var newParentsLeft = new ArrayList<BoolVar>(numPathsToCreate);
        var newParentsRight = new ArrayList<BoolVar>(numPathsToCreate);
        var model = getVariables().getFormulaModel();

        for (int i = 0; i < numPathsToCreate; ++i) {
            var leftParent = model.boolVar();
            var rightParent = model.boolVar();
            newParentsLeft.add(leftParent);
            newParentsRight.add(rightParent);
            model.addClauses(
                    LogOp.implies(
                            LogOp.or(leftParent, rightParent),
                            currentParents.get(i)
                    )
            );
            model.addClauses(LogOp.nand(
                            leftParent,
                            rightParent
                    )
            );
        }

        var leftPathIsTheSameList = new ArrayList<BoolVar>();
        var rightPathIsTheSameList = new ArrayList<BoolVar>();

        for (int path1Num = 0, global = 0; path1Num < numPathsToCreate; ++path1Num) {
            for (int path2Num = path1Num + 1; path2Num < numPathsToCreate; ++path2Num, ++global) {
                var pathPairIsTheSame = currentPathPairIsTheSame.get(global);
                var leftVar1 = newParentsLeft.get(path1Num);
                var leftVar2 = newParentsLeft.get(path2Num);
                var rightVar1 = newParentsRight.get(path2Num);
                var rightVar2 = newParentsRight.get(path2Num);
                var leftPathIsTheSame = model.boolVar();
                var rightPathIsTheSame = model.boolVar();
                leftPathIsTheSameList.add(leftPathIsTheSame);
                rightPathIsTheSameList.add(rightPathIsTheSame);

                model.addClauses(
                        LogOp.ifOnlyIf(
                                leftPathIsTheSame,
                                LogOp.and(
                                        pathPairIsTheSame,
                                        leftVar1,
                                        leftVar2
                                )
                        )
                );
                model.addClauses(
                        LogOp.ifOnlyIf(
                                rightPathIsTheSame,
                                LogOp.and(
                                        pathPairIsTheSame,
                                        rightVar1,
                                        rightVar2
                                )
                        )
                );
            }
        }

        currentParents = newParentsLeft;
        currentPathPairIsTheSame = leftPathIsTheSameList;
        e.getExp1().visit(this);
        currentParents = newParentsRight;
        currentPathPairIsTheSame = rightPathIsTheSameList;
        e.getExp2().visit(this);

        return null;
    }

    @Override
    public Void visitEmptyExpression(EmptyExpression e) {
        return null;
    }

    @Override
    public Void visitXorExpression(XorExpression<NodeType> e) {
        var newParentsLeft = new ArrayList<BoolVar>(numPathsToCreate);
        var newParentsRight = new ArrayList<BoolVar>(numPathsToCreate);
        var model = getVariables().getFormulaModel();

        for (int i = 0; i < numPathsToCreate; ++i) {
            var leftParent = model.boolVar();
            var rightParent = model.boolVar();
            newParentsLeft.add(leftParent);
            newParentsRight.add(rightParent);
            model.addClauses(
                    LogOp.implies(
                            LogOp.or(leftParent, rightParent),
                            currentParents.get(i)
                    )
            );
            model.addClauses(LogOp.nand(
                            leftParent,
                            rightParent
                    )
            );
//            model.sum(new BoolVar[]{leftParent, rightParent}, "<=", 1);
        }

        var leftPathIsTheSameList = new ArrayList<BoolVar>();
        var rightPathIsTheSameList = new ArrayList<BoolVar>();

        for (int path1Num = 0, global = 0; path1Num < numPathsToCreate; ++path1Num) {
            for (int path2Num = path1Num + 1; path2Num < numPathsToCreate; ++path2Num, ++global) {
                var pathPairIsTheSame = currentPathPairIsTheSame.get(global);
                var leftVar1 = newParentsLeft.get(path1Num);
                var leftVar2 = newParentsLeft.get(path2Num);
                var rightVar1 = newParentsRight.get(path1Num);
                var rightVar2 = newParentsRight.get(path2Num);
                var leftPathIsTheSame = model.boolVar();
                var rightPathIsTheSame = model.boolVar();
                leftPathIsTheSameList.add(leftPathIsTheSame);
                rightPathIsTheSameList.add(rightPathIsTheSame);

                model.addClauses(
                        LogOp.ifOnlyIf(
                                leftPathIsTheSame,
                                LogOp.and(
                                        pathPairIsTheSame,
                                        leftVar1,
                                        leftVar2
                                )
                        )
                );
                model.addClauses(
                        LogOp.ifOnlyIf(
                                rightPathIsTheSame,
                                LogOp.and(
                                        pathPairIsTheSame,
                                        rightVar1,
                                        rightVar2
                                )
                        )
                );
                // same paths can't split on a XOR node
                model.addClauses(
                        LogOp.implies(
                                pathPairIsTheSame,
                                LogOp.xor(
                                        leftPathIsTheSame,
                                        rightPathIsTheSame
                                )
                        )
                );
            }
        }

        currentParents = newParentsLeft;
        currentPathPairIsTheSame = leftPathIsTheSameList;
        e.getExp1().visit(this);
        currentParents = newParentsRight;
        currentPathPairIsTheSame = rightPathIsTheSameList;
        e.getExp2().visit(this);

        return null;
    }

    @Override
    public Void visitLabelExpression(LabelExpression<NodeType> e) {
        getVariables().getLabelToVariablesFulfillingThem().computeIfAbsent(
                e.getLabel(),
                label -> new ArrayList<>()
        ).addAll(
                currentParents
        );
        return null;
    }

    @Override
    public Void visitPointerExpression(PointerExpression<NodeType> e) {
        var nodeType = e.getPointee();
        var formulaVariables = getVariables();

        var nodeTypeVars = formulaVariables.getNodeTypeToVar().computeIfAbsent(
                nodeType,
                (ignored) -> IntStream.range(0, numPathsToCreate)
                        .mapToObj(x -> this.getVariables().getFormulaModel().boolVar())
                        .toList()
        );

        // add current parents to this node type's parents
        for (int i = 0; i < currentParents.size(); ++i) {
            var nodeTypeVar = nodeTypeVars.get(i);
            var parent = currentParents.get(i);
            formulaVariables.getNodeTypeVarToParentVar().computeIfAbsent(
                    nodeTypeVar,
                    nodeTypeVar1 -> new ArrayList<>()
            ).add(parent);
        }

        // add current path pairs same to this node type's path pairs same
        var pathPairs = this.nodeType2pathPairReachesItTheSame.get(nodeType);
        if (Objects.isNull(pathPairs)) {
            this.nodeType2pathPairReachesItTheSame.put(nodeType,
                    currentPathPairIsTheSame);
        } else {
            var mergedPathPairVars = new ArrayList<BoolVar>();
            var model = formulaVariables.getFormulaModel();
            for (int i = 0; i < pathPairs.size(); ++i) {
                var pathPair = pathPairs.get(i);
                var curPathPair = currentPathPairIsTheSame.get(i);
                var newPathPair = model.boolVar();
                model.addClauses(LogOp.ifOnlyIf(
                                LogOp.or(curPathPair, pathPair),
                                newPathPair
                        )
                );
                mergedPathPairVars.add(newPathPair);
            }
            nodeType2pathPairReachesItTheSame.put(
                    nodeType,
                    mergedPathPairVars
            );
        }

        return null;
    }
}
