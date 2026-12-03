package pgschema.validation.parser.listener.expression;

import pgschema.validation.schema.GraphObjectType;

import java.util.Stack;

public class ExprPartBuilder<T extends GraphObjectType> {
    private Stack<ExprPart<T>> stack;

    public ExprPartBuilder(){
        this.stack = new Stack<>();
    }

    public ExprPart<T> getPartialExpression() {
        if (stack.isEmpty()) return new EmptyExprPart<>();
        return this.stack.pop();
    }

//    public void addLabelOrRef(String value) {
//        stack.add((ExprPart<T>) new LabelOrRefExprPart<T>(value));
//    }

    public void addLabel(String valuename) { stack.add((ExprPart<T>) new LabelOrRefExprPart<>(valuename, true)); }

    public void addRef(String refname) { stack.add((ExprPart<T>) new LabelOrRefExprPart<>(refname, false)); }

    public void addOperator(ExprOperator op) {
        if (stack.size() < 2) throw new RuntimeException("Severe Parsing Error: Invalid Expression Parsed");

        var expr1 = this.stack.pop();
        var expr2 = this.stack.pop();
        stack.add(new OperatorExprPart<>(op, expr1, expr2));
    }
}
