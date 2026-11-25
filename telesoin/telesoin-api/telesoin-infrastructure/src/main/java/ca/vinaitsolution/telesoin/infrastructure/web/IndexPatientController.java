package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.interfacage.InterrogerLIndexPatient;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * L'index patient maître, interrogé à l'inscription (critère 19.9, ADR-0111). En POST : un nom ou un NAM cherché ne
 * doit pas rester dans les journaux d'adresses.
 */
@RestController
@RequestMapping("/api/registre-usagers/index-patient")
public class IndexPatientController {

    private final InterrogerLIndexPatient interroger;
    private final FournisseurContexte fournisseurContexte;

    public IndexPatientController(InterrogerLIndexPatient interroger, FournisseurContexte fournisseurContexte) {
        this.interroger = interroger;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** La personne retenue, par l'identifiant que l'index lui donne. */
    public record DemandeRetenue(@NotBlank @Size(max = 199) String identifiant) {
    }

    @PostMapping("/recherche")
    public InterrogerLIndexPatient.VueReponse chercher(HttpServletRequest requete,
            @RequestBody InterrogerLIndexPatient.Recherche recherche) {
        return interroger.chercher(fournisseurContexte.depuis(requete), recherche);
    }

    @PostMapping("/retenue")
    public InterrogerLIndexPatient.VueRetenue retenir(HttpServletRequest requete,
            @Valid @RequestBody DemandeRetenue demande) {
        return interroger.retenir(fournisseurContexte.depuis(requete), demande.identifiant());
    }
}
