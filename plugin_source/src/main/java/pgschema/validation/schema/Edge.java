package pgschema.validation.schema;

import java.util.List;
import java.util.Map;

public interface Edge extends GraphObject {
    Map<String, ? extends PropertyType> getProperties();

    List<String> getLabels();

    Node getLeftNode();

    Node getRightNode();
}
