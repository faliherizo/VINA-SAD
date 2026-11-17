package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.journal.VerifierLIntegriteDuJournal;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** FONC-S02 (ADR-0013) — l'établissement vérifie que son journal n'a pas été altéré. */
@RestController
@RequestMapping("/api/utilisation/journal/integrite")
public class IntegriteDuJournalController {

    private final VerifierLIntegriteDuJournal verifier;
    private final FournisseurContexte fournisseurContexte;

    public IntegriteDuJournalController(VerifierLIntegriteDuJournal verifier,
                                        FournisseurContexte fournisseurContexte) {
        this.verifier = verifier;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public VerifierLIntegriteDuJournal.VueIntegrite verifier(HttpServletRequest requete) {
        return verifier.executer(fournisseurContexte.depuis(requete));
    }
}
