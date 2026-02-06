from langgraph.graph import StateGraph, END
from .state import GraphState
from .nodes import analyst_node, reviewer_node

graph = StateGraph(GraphState)

graph.add_node("analyst", analyst_node)
graph.add_node("reviewer", reviewer_node)

graph.set_entry_point("analyst")
graph.add_edge("analyst", "reviewer")

def route_review(state: GraphState):
    if state.is_approved or state.iterations >=3:
        return "end"
    else:
        return "refactor"
    
graph.add_conditional_edges(
    "reviewer",
    route_review,
    {
        "end": END,
        "refactor": "analyst"
    }
)

app = graph.compile()