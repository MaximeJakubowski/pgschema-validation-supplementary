package pgschema.validation.matching.formula.edge;

import lombok.Getter;
import org.chocosolver.solver.constraints.nary.cnf.LogOp;
import org.chocosolver.solver.variables.BoolVar;
import pgschema.validation.matching.formula.node.FormulaCreatorNodeTypeExpressionVisitor;
import pgschema.validation.schema.Edge;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.expression.*;

import java.util.*;
import java.util.stream.IntStream;

public class FormulaCreatorEdgeTypeExpressionVisitor implements EdgeTypeExpressionVisitor<Void> {
    @Getter
    private final FormulaVariables variables;
    private final Edge edge;
    private final short numPathsToCreateEdge;
    private final short numPathsToCreateLeftEndpoint;
    private final short numPathsToCreateRightEndpoint;
    private final Map<EdgeType, List<BoolVar>> edgeType2pathPairReachesItTheSame;

    @Getter
    private final FormulaCreatorNodeTypeExpressionVisitor leftEndpointVisitor;

    @Getter
    private final FormulaCreatorNodeTypeExpressionVisitor rightEndpointVisitor;
    private List<BoolVar> currentPathPairIsTheSame = new ArrayList<>();
    private List<BoolVar> currentParents = new ArrayList<>();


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
        this.edgeType2pathPairReachesItTheSame = new HashMap<>();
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
                IntStream.range(0, getNumPathsAll())
                        .mapToObj(x -> this.getVariables().getFormulaModel().boolVar())
                        .toList()
        );
        setCurrentParentsToEdgeTypeVariable(edgeType);
        setPathPairIsTheSameToEdgeTypePathPairReachesTheSame(edgeType);
        addLabelPropertySpecToFormula(edgeType);
        edgeType.expression().visit(this);

        leftEndpointVisitor.setCurrentParents(formulaVariables.edgeTypeToVar.get(edgeType)
                .subList(0, numPathsToCreateLeftEndpoint));
        // we can only visit the eps once all path pairs vars have been set
        // we have to do that in the visit edge type method
        leftEndpointVisitor.setCurrentPathPairIsTheSame(
                edgeType2pathPairReachesItTheSame.get(edgeType).subList(
                        0, numPathsToCreateLeftEndpoint * (numPathsToCreateLeftEndpoint - 1) / 2
                )
        );

        edgeType.endpoint1Expr().visit(leftEndpointVisitor);

        rightEndpointVisitor.setCurrentParents(formulaVariables.edgeTypeToVar.get(edgeType)
                .subList(numPathsToCreateLeftEndpoint + numPathsToCreateEdge,
                        getNumPathsAll()
                )
        );
        // we can only visit the eps once all path pairs vars have been set
        // we have to do that in the visit edge type method
        var pathPairReachesEdgeTypeTheSameVars = edgeType2pathPairReachesItTheSame.get(edgeType);
        rightEndpointVisitor.setCurrentPathPairIsTheSame(
                pathPairReachesEdgeTypeTheSameVars.subList(
                        // we only need right paths x right paths here
                        // as left paths or edge paths will NEVER go inside right endpoint expr
                        pathPairReachesEdgeTypeTheSameVars.size() - (numPathsToCreateRightEndpoint *
                                (numPathsToCreateRightEndpoint - 1) / 2),
                        pathPairReachesEdgeTypeTheSameVars.size()
                )
        );
        edgeType.endpoint2Expr().visit(rightEndpointVisitor);

    }

    private void setCurrentParentsToEdgeTypeVariable(EdgeType edgeType) {
        var formulaVariables = this.getVariables();
        currentParents = formulaVariables.edgeTypeToVar.get(edgeType);
    }

    private void setPathPairIsTheSameToEdgeTypePathPairReachesTheSame(EdgeType edgeType) {
        var allPathsNum = getNumPathsAll();
        this.currentPathPairIsTheSame = edgeType2pathPairReachesItTheSame.computeIfAbsent(
                edgeType,
                ignored -> IntStream.range(0,
                                allPathsNum * (allPathsNum - 1) / 2)
                        .mapToObj(x -> {
                            var variable = this.getVariables().getFormulaModel().boolVar();
                            this.getVariables().getFormulaModel().addClauseTrue(variable);
                            return variable;
                        })
                        .toList()
        );
    }

    private void addLabelPropertySpecToFormula(EdgeType edgeType) {
        var labelPropertySpec = edgeType.labelPropertySpec();
        var edgeTypeVars = this.getVariables().getEdgeTypeToVar().get(edgeType);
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
                            prevVars.addAll(edgeTypeVars);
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
                                prevVars.addAll(edgeTypeVars);
                                return prevVars;
                            }
                    )
            );
        }

    }

    // TODO: this code is literally copy-pasted from node type visitor...
    @Override
    public Void visitAndExpression(AndExpression<EdgeType> e) {
        var numPathsToCreate = getNumPathsAll();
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

    // TODO: so much duplicated code from node type visitor...
    @Override
    public Void visitXorExpression(XorExpression<EdgeType> e) {
        var numPathsToCreate = getNumPathsAll();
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
    public Void visitLabelExpression(LabelExpression<EdgeType> e) {
        // TODO: only edge paths can fulfill labels... right?
        // TODO: ! IMPORTANT !
        getVariables().getLabelToVariablesFulfillingThem().computeIfAbsent(
                e.getLabel(),
                label -> new ArrayList<>()
        ).addAll(
                currentParents.subList(numPathsToCreateLeftEndpoint,
                        numPathsToCreateLeftEndpoint + numPathsToCreateEdge)
        );
        return null;
    }

    @Override
    public Void visitPointerExpression(PointerExpression<EdgeType> e) {
        var edgeType = e.getPointee();
        var formulaVariables = getVariables();
        var numPathsToCreate = getNumPathsAll();

        var edgeTypeVars = formulaVariables.getEdgeTypeToVar().computeIfAbsent(
                edgeType,
                (ignored) -> IntStream.range(0, numPathsToCreate)
                        .mapToObj(x -> this.getVariables().getFormulaModel().boolVar())
                        .toList()
        );

        // add current parents to this edge type's parents
        for (int i = 0; i < currentParents.size(); ++i) {
            var edgeTypeVar = edgeTypeVars.get(i);
            var parent = currentParents.get(i);
            formulaVariables.getEdgeTypeVarToParentVar().computeIfAbsent(
                    edgeTypeVar,
                    ignored -> new ArrayList<>()
            ).add(parent);
        }

        // add current path pairs same to this edge type's path pairs same
        var pathPairs = this.edgeType2pathPairReachesItTheSame.get(edgeType);
        if (Objects.isNull(pathPairs)) {
            this.edgeType2pathPairReachesItTheSame.put(edgeType,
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
            edgeType2pathPairReachesItTheSame.put(
                    edgeType,
                    mergedPathPairVars
            );
        }

        return null;
    }
}
