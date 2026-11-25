package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.journal.VerifierLesAncragesDuJournal;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Devis 16.14 (ADR-0115) — l'établissement confronte son journal aux témoins du coffre externe. */
@RestController
@RequestMapping("/api/utilisation/journal/ancrages")
public class AncragesDuJournalController {

    private final VerifierLesAncragesDuJournal verifier;
    private final FournisseurContexte fournisseurContexte;

    public AncragesDuJournalController(VerifierLesAncragesDuJournal verifier, FournisseurContexte fournisseurContexte) {
        this.verifier = verifier;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public VerifierLesAncragesDuJournal.VueAncrages verifier(HttpServletRequest requete) {
        return verifier.executer(fournisseurContexte.depuis(requete));
    }
}
