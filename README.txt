STUDYBUDDY - Group Project (Java)
==================================

StudyBuddy is a web application that helps students manage their
studies: a class timetable, an assignment/exam tracker with an AI
priority sorter, and a campus updates board that imports real
announcements from the Universiti Malaya website.

Everything is written in Java. The backend runs the JDK's built-in
HTTP server and generates the web pages itself (no frameworks,
no external libraries).

REQUIREMENTS
------------
- Java 17 or newer (JDK, includes the javac compiler)
- Any modern browser (Chrome recommended)
- Internet connection (only for the AI feature and the live
  university-news import; all other features work offline)

HOW TO RUN
----------
1. Extract this zip into one folder.
2. Open a terminal / command prompt in that folder (the folder that
   contains this README).
3. Compile all source files:

       javac -d out main/Main.java access/Access.java home/Home.java ui/Ui.java data/DataStore.java exception/*.java tracker/track/*.java timetable/timetable/*.java update/hacathon11/src/hacathon11/*.java

4. Start the app:

       java -cp out main.Main

5. Chrome opens automatically at http://localhost:8000.
   If it does not, open that address manually.
6. Log in with any 8-digit student ID (e.g. 12345678).
   Each ID gets its own data files, so every student's
   schedule, tasks and updates are kept separately.
7. Press Ctrl+C in the terminal to stop the app.

FILES & FOLDERS
---------------
main/Main.java            - program entry point, HTTP server and routing
access/Access.java        - login, session cookie, per-user ID
home/                     - "Your Space" menu and farewell page
ui/Ui.java                - shared look & feel (logo, colors, scenery)
exception/                - custom exception hierarchy for requests
tracker/track/            - assignment/exam tracker + AI feature
timetable/timetable/      - class schedule feature
update/hacathon11/        - campus updates board + UM website importer
data/DataStore.java       - login log (data/store.txt)

DATA FILES (.txt)
-----------------
Created automatically while using the app, one set per student ID:
  tracker_<id>.txt      - tracked tasks (title, due date, state, reminders)
  timetable_<id>.txt    - class schedule entries
  updates_<id>.txt      - update board posts (manual + imported)
  data/store.txt        - login history

Sample files for student 11111111 are included. Delete them if you
want to start fresh - they will be recreated on login.

TROUBLESHOOTING
---------------
- "Address already in use": another server is still running.
  Close it (Ctrl+C) and start again.
- AI sort / AI assist needs an internet connection; all other
  features work fully offline.
