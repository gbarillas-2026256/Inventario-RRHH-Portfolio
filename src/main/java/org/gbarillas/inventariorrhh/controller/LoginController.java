package org.gbarillas.inventariorrhh.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ShiftAttendant;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.PasswordHasher;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.LoginService;
import org.gbarillas.inventariorrhh.service.LoginService.LoginException;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controller de la pantalla de login (login.fxml).
 */
public class LoginController {

    @FXML private HBox rootPane;
    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private ImageView imgHemiciclo;
    @FXML private StackPane photoPane;

    @FXML
    private void initialize() {
        imgHemiciclo.fitWidthProperty().bind(photoPane.widthProperty());
        imgHemiciclo.fitHeightProperty().bind(photoPane.heightProperty());
        imgHemiciclo.setPreserveRatio(false);
    }

    @FXML
    private void onLogin(ActionEvent event) {
        lblError.setText("");

        String username = txtUsuario.getText();
        String password = txtPassword.getText();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Inicio de sesión",
                () -> {
                    Db db = new Db(AppConfig.load());
                    LoginService loginService = new LoginService(db, new PasswordHasher());
                    return loginService.login(username, password);
                },
                session -> manejarLoginExitoso(session),
                error -> {
                    if (error instanceof LoginException le) {
                        lblError.setText(le.getMessage());
                    } else {
                        Errores.mostrar("Error de conexión", "Inicio de sesión", error);
                    }
                }
        );
    }

    private void manejarLoginExitoso(UserSession session) {
        Sesion.get().setUserSession(session);

        if (session.getPersonId() != null && session.getPersonName() != null) {
            Sesion.get().setShiftAttendant(new ShiftAttendant(
                    session.getPersonId(),
                    session.getPersonName()
            ));
        }

        Stage stage = (Stage) txtUsuario.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Inventario RR.HH. — Congreso de la República");
    }
}
