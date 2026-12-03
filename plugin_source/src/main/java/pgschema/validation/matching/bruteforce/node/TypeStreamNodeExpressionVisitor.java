package pgschema.validation.matching.bruteforce.node;

import pgschema.validation.matching.bruteforce.BaseType;
import pgschema.validation.matching.bruteforce.BaseTypeFactory;
import pgschema.validation.matching.common.StreamUtils;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

public class TypeStreamNodeExpressionVisitor implements ExpressionVisitor<Stream<BaseType>, NodeType> {
    private final BaseTypeFactory baseTypeFactory;

    public TypeStreamNodeExpressionVisitor(BaseTypeFactory baseTypeFactory) {
        this.baseTypeFactory = baseTypeFactory;
    }

    @Override
    public Stream<BaseType> visitAndExpression(AndExpression<NodeType> e) {
        var stream1 = e.getExp1().visit(this);
        var stream2 = e.getExp2().visit(this);
        return StreamUtils.outerJoinStreams(
                stream1,
                stream2,
                (maybe1, maybe2) -> {
                    if (maybe1.isEmpty()) {
                        return maybe2.get();
                    }
                    if (maybe2.isEmpty()) {
                        return maybe1.get();
                    }
                    return maybe1.get().or(maybe2.get());
                });
    }

    @Override
    public Stream<BaseType> visitEmptyExpression(EmptyExpression e) {
        return Stream.of(baseTypeFactory.createEmptyBaseType());
    }

    @Override
    public Stream<BaseType> visitXorExpression(XorExpression<NodeType> e) {
        var stream1 = e.getExp1().visit(this);
        var stream2 = e.getExp2().visit(this);

        return Stream.concat(stream1, stream2);
    }

    @Override
    public Stream<BaseType> visitLabelExpression(LabelExpression<NodeType> e) {
        return Stream.of(this.baseTypeFactory.createSimpleType(
                List.of(e.getLabel()),
                Collections.emptyList()));
    }

    @Override
    public Stream<BaseType> visitPointerExpression(PointerExpression<NodeType> e) {
        // TODO: cache the node type's base types in memory to avoid creating it
        // multiple times?
        var nodeType = e.getPointee();
        var nodeTypeBaseTypes = nodeType.expression().visit(this);
        var labelPropertySpec = nodeType.labelPropertySpec();
        var propertiesBaseType = baseTypeFactory.createSimpleType(
                Collections.emptyList(),
                labelPropertySpec.properties().values(),
                labelPropertySpec.areLabelsOpen(),
                labelPropertySpec.arePropertiesOpen());

        return StreamUtils.outerJoinStreams(
                nodeTypeBaseTypes,
                Stream.of(propertiesBaseType),
                (maybe1, maybe2) -> {
                    if (maybe1.isEmpty()) {
                        return maybe2.get();
                    }
                    if (maybe2.isEmpty()) {
                        return maybe1.get();
                    }
                    return maybe1.get().or(maybe2.get());
                });
    }
}
