from dotenv import load_dotenv
from .state import GraphState
from langchain_google_genai import ChatGoogleGenerativeAI

load_dotenv()

llm = ChatGoogleGenerativeAI(model = "gemini-3-flash")

def analyst_node(state: GraphState):
    print("---ANALYZING SELENIUM CODE---")
    prompt = f"""Analyze this {state.language} code using {state.frameworks}. 
    Focus on: 
    1. Correct TestNG annotations (@Test, @BeforeMethod).
    2. Proper WebDriver wait strategies, explicit wait etc.
    3. Locators efficiency.
    4. Accurate usage of Assertion Statements.
    5. Good programming practices.
    6. Simple and easy to understand code.
    
    Code: {state.raw_code}"""

    try:    
        response = llm.invoke(prompt)
        return {"messages": [response], "iterations": state.iterations + 1}
    except Exception as e:
        print("Error generating Analyst Results:", e)
    
def reviewer_node(state: GraphState):
    print("--- GENERATING REVIEW REPORT ---")
    
    if not state.messages:
        return {"review_report": "No analysis found.", "is_approved": False}
    
    last_message = state.messages[-1].content
    
    prompt = f"""Based on this analysis: {last_message}
    Does the code follow best practices? 
    Reply with 'APPROVED' if it's perfect, or provide a list of 'FIXES' if it's not.
    """

    try: 
        response = llm.invoke(prompt)
        approved = "APPROVED" in response.content.upper()
        return {"review_report": response.content, "is_approved": approved}
    except Exception as e:
        print("Error generating reviewer result:", e)
