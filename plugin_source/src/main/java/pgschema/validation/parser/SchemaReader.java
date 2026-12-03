package pgschema.validation.parser;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTreeWalker;
import pgschema.validation.parser.antlr4.PGSchemaLexer;
import pgschema.validation.parser.antlr4.PGSchemaParser;
import pgschema.validation.parser.listener.PGSchemaListenerImpl;
import pgschema.validation.schema.Schema;

public class SchemaReader {

    public static Schema fromString(String schemaStr) {
        var charStream = CharStreams.fromString(schemaStr);
        var lexer = new PGSchemaLexer(charStream);
        var tokens = new CommonTokenStream(lexer);
        var parser = new PGSchemaParser(tokens);
        var tree = parser.pgschema();

        var walker = new ParseTreeWalker();
        var listener = new PGSchemaListenerImpl();
        walker.walk(listener, tree);

        return listener.getSchema();
    }
}
