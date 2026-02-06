from typing import Annotated, List, Optional
from pydantic import BaseModel, Field
from langgraph.graph.message import add_messages

# Pydantic Model for the Graph
class GraphState(BaseModel):
    messages: Annotated[list, add_messages] = Field(default_factory=list)
    raw_code: str = ""
    review_report: str = ""
    is_approved: bool = False
    language: str = "Java"
    frameworks: List[str] = ['Selenium', 'TestNG']
    iterations: int = 0


