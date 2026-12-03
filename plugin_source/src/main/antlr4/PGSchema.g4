grammar PGSchema;

@header {
package pgschema.validation.parser.antlr4;
}

pgschema : ( createType ';' ?) +;

createType : createNodeType | createEdgeType | createGraphType;
createNodeType : 'CREATE NODE TYPE' ( 'ABSTRACT' ) ? nodeType ;
createEdgeType : 'CREATE EDGE TYPE' ( 'ABSTRACT' ) ? edgeType ;
createGraphType : 'CREATE GRAPH TYPE' graphType ;
graphType : typeName graphTypeMode graphTypeImports ? graphTypeElements ;
graphTypeMode : 'STRICT' | 'LOOSE' ;
graphTypeImports : 'IMPORTS' typeName (',' typeName ) * ;
graphTypeElements : '{' elementTypes ? '}' ;
elementTypes : elementType (',' elementType ) * ;
elementType : typeName | nodeType | edgeType ;
nodeType : '(' typeName labelPropertySpec ')' ;
edgeType : endpointType '-' middleType '->' endpointType ;
middleType : '[' typeName labelPropertySpec ']' ;
endpointType : '(' labelPropertySpec ')' ;
labelPropertySpec : (':' labelSpec ) ? 'OPEN' ? propertySpec ? ;
labelSpec : '(' labelSpec ')'
    | '[' labelSpec ']'
    | labelSpec ( ( '|' | '&' ) labelSpec | '?' )
    | label | '@' typeName ;
propertySpec : '{' ( properties (',' 'OPEN' ) ? | 'OPEN' ) ? '}' ;
properties : property (',' property ) * ;
property : ( 'OPTIONAL' ) ? key ( propertyType | listPropertyType );
listPropertyType : 'LIST<' propertyType '>' ;

typeName : StringLiteral ;
label : StringLiteral | QuotedString;
key : StringLiteral ;
propertyType : StringLiteral ;

StringLiteral : ('A'.. 'Z' | 'a'..'z' | '0'..'9' | '_' | '-' )+ ;

QuotedString : '"' ( ~["\\\r\n] | '\\' . )* '"';

LINE_COMMENT  : '--' ~[\r\n]* -> skip;
BLOCK_COMMENT : '/*' .*? '*/' -> skip;

NEWLINE           : ('\r'? '\n') -> skip;
WS                : [ \t\r\n]+ -> skip;
