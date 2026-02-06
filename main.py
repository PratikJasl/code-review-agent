from dotenv import load_dotenv
from app.graph import app
from datetime import datetime

load_dotenv()

def load_code_from_file(file_path):
    try:
        with open(file_path, 'r') as file:
            return file.read()
    except FileNotFoundError:
        print(f"❌ Error: File not found at {file_path}")
        return None

# Path to your Selenium Java file
java_file_path = "app/utils/code_to_review.java"
code_to_review = load_code_from_file(java_file_path)

if code_to_review:
    initial_State = {
        "raw_code": code_to_review,
        "task": "Do a deep, line by line Pull Request review on this Selenium, Java, TestNG automation code for a test case. Check for assertions, explit waits, best practices, security and bugs, and return improvement suggestions",
        "iterations": 0,
        "language": "Java",
        "frameworks": ["Selenium", "TestNG"],
        "messages": []
    }

    print("🚀 Starting Java/Selenium Code Review Agent...\n")

    final_event = None
    for event in app.stream(initial_State):
        print(f"--- Node {list(event.keys())[0]} is processing ---")
        final_event = event  # Keep track of the last state update

    # 3. Generate Human-Readable File
    report_filename = f"Review_Report_{datetime.now().strftime('%Y%m%d_%H%M%S')}.txt"
    
    # We pull the data from the final node update or state
    # In LangGraph stream, the last event usually contains the final 'reviewer' updates
    review_data = final_event.get("reviewer", {})
    report_content = review_data.get("review_report", "No report generated.")
    is_approved = review_data.get("is_approved", False)

    with open(report_filename, "w") as f:
        f.write("====================================================\n")
        f.write("       JAVA SELENIUM CODE REVIEW REPORT             \n")
        f.write(f"       Generated on: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}\n")
        f.write("====================================================\n\n")
        
        f.write(f"FILE REVIEWED: {java_file_path}\n")
        f.write(f"STATUS: {'✅ APPROVED' if is_approved else '❌ FIXES REQUIRED'}\n")
        f.write("-" * 52 + "\n\n")
        
        f.write("DETAILED FEEDBACK:\n")
        f.write(report_content)
        f.write("\n\n" + "=" * 52 + "\n")
        f.write("End of Report\n")

    print(f"\n✨ Review complete! Report saved to: {report_filename}")
else:
    print("Execution aborted due to missing input file.")