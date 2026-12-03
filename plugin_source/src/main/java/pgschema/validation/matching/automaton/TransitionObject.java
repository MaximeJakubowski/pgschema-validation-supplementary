package pgschema.validation.matching.automaton;

public class TransitionObject {
    public int nextState;
    public int position;
    public int encoding;
    public boolean isOptional = false;
    public boolean areLabelsOpen = false;
    public boolean arePropertiesOpen = false;
    public boolean areLeftNodeLabelsOpen = false;
    public boolean areLeftNodePropertiesOpen = false;
    public boolean areRightNodeLabelsOpen = false;
    public boolean areRightNodePropertiesOpen = false;

    public TransitionObject(int nextState) {
        this.nextState = nextState;
        this.position = 0;
        this.encoding = 0;
    }

    public TransitionObject(int nextState, int position, int encoding) {
        this.nextState = nextState;
        this.position = position;
        this.encoding = encoding;
    }

    public TransitionObject(int nextState, int position, int encoding, boolean isOptional) {
        this.nextState = nextState;
        this.position = position;
        this.encoding = encoding;
        this.isOptional = isOptional;
    }

    public TransitionObject(int nextState, boolean areLabelsOpen, boolean arePropertiesOpen) {
        this.nextState = nextState;
        this.position = 0;
        this.encoding = 0;
        this.areLabelsOpen = areLabelsOpen;
        this.arePropertiesOpen = arePropertiesOpen;
    }

    public TransitionObject(int nextState, boolean areLabelsOpen, boolean arePropertiesOpen,
            boolean isLeft) {
        this.nextState = nextState;
        this.position = 0;
        this.encoding = 0;
        if (isLeft) {
            this.areLeftNodeLabelsOpen = areLabelsOpen;
            this.areLeftNodePropertiesOpen = arePropertiesOpen;
        } else {
            this.areRightNodeLabelsOpen = areLabelsOpen;
            this.areRightNodePropertiesOpen = arePropertiesOpen;
        }
    }

    @Override
    public String toString() {
        return "TransitionObject{ nextState: " + this.nextState + ", position: " + this.position
                + ", encoding: " + this.encoding;
    }
}
