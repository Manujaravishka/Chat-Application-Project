module lk.ijse.chat_application_project {
    requires javafx.controls;
    requires javafx.fxml;



    opens lk.ijse.chat_application_project.client to javafx.fxml;
    opens lk.ijse.chat_application_project.server to javafx.fxml;
    exports lk.ijse.chat_application_project;
}