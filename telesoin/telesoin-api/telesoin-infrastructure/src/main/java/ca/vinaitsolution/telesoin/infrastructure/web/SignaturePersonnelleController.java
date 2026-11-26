package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.signature.SignerEnPersonne;
import ca.vinaitsolution.telesoin.application.signature.SignerLesDocuments;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSession;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * La signature personnelle d'un document chez le fournisseur de signature (critère 4.8, ADR-0126).
 *
 * <p>L'ouverture ({@code POST …/signature-personnelle}) est un acte de signature pour la porte du transport : elle
 * exige une preuve d'identité fraîche et la consomme (ADR-0025, ADR-0041); c'est cette preuve — son instant et ses
 * méthodes — que Télésoin atteste au fournisseur. La conclusion relit l'état chez le fournisseur; elle n'exige pas de
 * nouvelle preuve, puisque l'acte a été fait chez lui.
 */
@RestController
public class SignaturePersonnelleController {

    private static final String ADRESSE = "/api/signatures/usagers/{usager}/documents/{type}/{document}"
            + "/signature-personnelle";

    private final SignerEnPersonne enPersonne;
    private final FournisseurContexte fournisseurContexte;
    private final Clock horloge;

    public SignaturePersonnelleController(SignerEnPersonne enPersonne, FournisseurContexte fournisseurContexte,
                                          Clock horloge) {
        this.enPersonne = enPersonne;
        this.fournisseurContexte = fournisseurContexte;
        this.horloge = horloge;
    }

    public record Ouverture(@NotNull(message = "Indiquez l'étape : SIGNATURE, COSIGNATURE ou APPROBATION.")
                            Etape etape) {
    }

    /**
     * Ouvre la session du fournisseur. Une identité de développement (en-têtes) n'a pas de preuve de session : elle
     * n'atteste aucune méthode, et le niveau renforcé la refuse.
     */
    @PostMapping(ADRESSE)
    @ResponseStatus(HttpStatus.CREATED)
    public VueDeLaSession ouvrir(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                 @PathVariable String document, @Valid @RequestBody Ouverture ouverture) {
        PreuveDAuthentification preuve = EtablirLaSessionHttp.preuve(requete.getSession(false))
                .orElseGet(() -> new PreuveDAuthentification(horloge.instant(), Set.of()));
        return enPersonne.ouvrir(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document), ouverture.etape(), preuve, requete.getLocale());
    }

    @PostMapping(ADRESSE + "/{enveloppe}/conclusion")
    public VueDuDocument conclure(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                  @PathVariable String document, @PathVariable String enveloppe) {
        return enPersonne.conclure(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document), new EnveloppeDeSignature(enveloppe));
    }

    @PostMapping(ADRESSE + "/{enveloppe}/annulation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annuler(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                        @PathVariable String document, @PathVariable String enveloppe) {
        enPersonne.annuler(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document), new EnveloppeDeSignature(enveloppe));
    }

    /** L'état de la signature a changé sous la personne : rien n'est consigné, elle relit ou rouvre. */
    @ExceptionHandler(ActeDeSignatureEnConflit.class)
    public ProblemDetail enConflit(ActeDeSignatureEnConflit conflit) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        probleme.setTitle("Signature personnelle dans un autre état");
        probleme.setDetail(conflit.getMessage());
        return probleme;
    }

    /** Le fournisseur ne répond pas : rien n'est consigné, la personne réessaie. */
    @ExceptionHandler(SignatureElectroniqueIndisponible.class)
    public ProblemDetail indisponible(SignatureElectroniqueIndisponible indisponible) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        probleme.setTitle("Signature électronique indisponible");
        probleme.setDetail(indisponible.getMessage() + " Aucun acte n'a été consigné.");
        return probleme;
    }
}
