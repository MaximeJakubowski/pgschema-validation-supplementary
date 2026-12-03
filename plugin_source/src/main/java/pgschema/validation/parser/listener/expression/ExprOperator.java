package pgschema.validation.parser.listener.expression;

public enum ExprOperator {
    AND("&"),
    XOR("|");

    private final String symbol;
    ExprOperator(String symbol) {
        this.symbol = symbol;
    }

    public static ExprOperator fromSymbol(String text) {
        for (ExprOperator op : ExprOperator.values()) {
            if (op.symbol.equals(text)) {
                return op;
            }
        }
        throw new IllegalArgumentException("No enum constant found for symbol: " + text);
    }
}
