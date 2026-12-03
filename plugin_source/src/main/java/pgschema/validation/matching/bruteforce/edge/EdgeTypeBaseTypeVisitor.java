package pgschema.validation.matching.bruteforce.edge;

import org.apache.commons.lang3.tuple.ImmutableTriple;
import org.apache.commons.lang3.tuple.Triple;
import pgschema.validation.matching.bruteforce.BaseType;
import pgschema.validation.matching.bruteforce.BaseTypeFactory;
import pgschema.validation.matching.common.StreamUtils;
import pgschema.validation.matching.bruteforce.node.TypeStreamNodeExpressionVisitor;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;


public class EdgeTypeBaseTypeVisitor implements ExpressionVisitor<Stream<Triple<BaseType, BaseType, BaseType>>, EdgeType> {
    private final BaseTypeFactory leftNodeBaseTypeFactory;
    private final BaseTypeFactory rightNodeBaseTypeFactory;

    private final BaseTypeFactory edgeBaseTypeFactory;
    private final ExpressionVisitor<Stream<BaseType>, NodeType> leftNodeTypeVisitor;
    private final ExpressionVisitor<Stream<BaseType>, NodeType> rightNodeTypeVisitor;

    // we need two different type factories - one for each node
    public EdgeTypeBaseTypeVisitor(BaseTypeFactory leftNodeBaseTypeFactory,
                                   BaseTypeFactory rightNodeBaseTypeFactory,
                                   BaseTypeFactory edgeBaseTypeFactory) {
        this.leftNodeBaseTypeFactory = leftNodeBaseTypeFactory;
        this.rightNodeBaseTypeFactory = rightNodeBaseTypeFactory;
        this.edgeBaseTypeFactory = edgeBaseTypeFactory;
        this.leftNodeTypeVisitor = new TypeStreamNodeExpressionVisitor(leftNodeBaseTypeFactory);
        this.rightNodeTypeVisitor = new TypeStreamNodeExpressionVisitor(rightNodeBaseTypeFactory);
    }


    @Override
    public Stream<Triple<BaseType, BaseType, BaseType>> visitAndExpression(AndExpression<EdgeType> e) {
        var stream1 = e.getExp1().visit(this);
        var stream2 = e.getExp2().visit(this);

        return StreamUtils.outerJoinStreams(stream1, stream2, (maybeX, maybeY) -> {
            var x = maybeX.orElse(new ImmutableTriple<>(
                    leftNodeBaseTypeFactory.createEmptyBaseType(),
                    edgeBaseTypeFactory.createEmptyBaseType(),
                    rightNodeBaseTypeFactory.createEmptyBaseType()
            ));
            var y = maybeY.orElse(new ImmutableTriple<>(
                    leftNodeBaseTypeFactory.createEmptyBaseType(),
                    edgeBaseTypeFactory.createEmptyBaseType(),
                    rightNodeBaseTypeFactory.createEmptyBaseType()
            ));
            return new ImmutableTriple<>(
                    y.getLeft()
                            .or(x.getLeft()),
                    y.getMiddle().or(x.getMiddle()),
                    y.getRight().or(x.getRight())
            );
        });
    }

    @Override
    public Stream<Triple<BaseType, BaseType, BaseType>> visitEmptyExpression(EmptyExpression e) {
        return Stream.empty();
    }

    @Override
    public Stream<Triple<BaseType, BaseType, BaseType>> visitXorExpression(XorExpression<EdgeType> e) {
        return Stream.concat(e.getExp1().visit(this), e.getExp2().visit(this));
    }

    @Override
    public Stream<Triple<BaseType, BaseType, BaseType>> visitLabelExpression(LabelExpression<EdgeType> e) {
        return Stream.of(new ImmutableTriple<>(
                        leftNodeBaseTypeFactory.createEmptyBaseType(),
                        edgeBaseTypeFactory.createSimpleType(List.of(e.getLabel()), Collections.emptyList()),
                        rightNodeBaseTypeFactory.createEmptyBaseType()
                )
        );
    }


    @Override
    public Stream<Triple<BaseType, BaseType, BaseType>> visitPointerExpression(PointerExpression<EdgeType> e) {
        var edgeTypeExpr = e.getPointee();
        Stream<Triple<BaseType, BaseType, BaseType>> edgeBaseTypes = edgeTypeExpr.expression().visit(this);
        Stream<BaseType> leftEndpointBaseTypes = edgeTypeExpr.endpoint1Expr().visit(this.leftNodeTypeVisitor);
        Stream<BaseType> rightEndpointBaseTypes = edgeTypeExpr.endpoint2Expr().visit(this.rightNodeTypeVisitor);
        var labelPropertySpec = edgeTypeExpr.labelPropertySpec();
        BaseType propertiesBaseType = edgeBaseTypeFactory.createSimpleType(
                Collections.emptyList(),
                labelPropertySpec.properties().values(),
                labelPropertySpec.areLabelsOpen(),
                labelPropertySpec.arePropertiesOpen()
        );

        // now do natural join left X middle X right, where
        // middle := labelPropertySpec X edgeBaseTypes
        // to do such a join, we have to materialize at least 2 collections... (e.g. left, right node types and then iterate over the edges)

        Stream<Triple<BaseType, BaseType, BaseType>> leftRightJoin = StreamUtils.outerJoinStreams(
                leftEndpointBaseTypes,
                rightEndpointBaseTypes,
                (maybeLeftBaseType, maybeRightBaseType) -> {
                    var left = maybeLeftBaseType.orElse(leftNodeBaseTypeFactory.createEmptyBaseType());
                    var right = maybeRightBaseType.orElse(rightNodeBaseTypeFactory.createEmptyBaseType());

                    return new ImmutableTriple<>(
                            left,
                            edgeBaseTypeFactory.createEmptyBaseType(),
                            right
                    );
                }
        );

        // join propertiesBaseType with edge base Types
        edgeBaseTypes = StreamUtils.outerJoinStreams(
                edgeBaseTypes,
                Stream.of(propertiesBaseType),
                (Optional<Triple<BaseType, BaseType, BaseType>> maybeEdgeBaseType,
                 Optional<BaseType> maybePropertiesBaseType) -> {
                    if (maybePropertiesBaseType.isEmpty()) {
                        return maybeEdgeBaseType.orElse(
                                new ImmutableTriple<>(
                                        leftNodeBaseTypeFactory.createEmptyBaseType(),
                                        edgeBaseTypeFactory.createEmptyBaseType(),
                                        rightNodeBaseTypeFactory.createEmptyBaseType()
                                )
                        );
                    }

                    BaseType propertiesBT = maybePropertiesBaseType.get();
                    if (maybeEdgeBaseType.isEmpty()) {
                        return new ImmutableTriple<>(
                                leftNodeBaseTypeFactory.createEmptyBaseType(),
                                propertiesBT,
                                rightNodeBaseTypeFactory.createEmptyBaseType()
                        );
                    }

                    Triple<BaseType, BaseType, BaseType> edgeBT = maybeEdgeBaseType.get();
                    return new ImmutableTriple<>(
                            edgeBT.getLeft(),
                            propertiesBT.or(edgeBT.getMiddle()),
                            edgeBT.getRight()
                    );
                }
        );

        // join endpoint types with edge base types
        return StreamUtils.outerJoinStreams(
                leftRightJoin,
                edgeBaseTypes,
                (Optional<Triple<BaseType, BaseType, BaseType>> maybeLeftRightBaseType,
                 Optional<Triple<BaseType, BaseType, BaseType>> maybeEdgeBaseType) -> {
                    Triple<BaseType, BaseType, BaseType> leftRight = maybeLeftRightBaseType.orElse(new ImmutableTriple<>(
                                    leftNodeBaseTypeFactory.createEmptyBaseType(),
                                    edgeBaseTypeFactory.createEmptyBaseType(),
                                    rightNodeBaseTypeFactory.createEmptyBaseType()
                            )
                    );
                    var edge = maybeEdgeBaseType.orElse(new ImmutableTriple<>(
                                    leftNodeBaseTypeFactory.createEmptyBaseType(),
                                    edgeBaseTypeFactory.createEmptyBaseType(),
                                    rightNodeBaseTypeFactory.createEmptyBaseType()
                            )
                    );
                    return new ImmutableTriple<>(
                            leftRight.getLeft().or(edge.getLeft()),
                            edge.getMiddle(),
                            leftRight.getRight().or(edge.getRight())
                    );
                }
        );
    }
}
