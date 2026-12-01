package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.signature.ConfigurerLesSignatures;
import ca.vinaitsolution.telesoin.application.signature.FileDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.SignerLesDocuments;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueATraiter;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaVerification;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDesRegles;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Signature, cosignature et approbation des documents cliniques (critère 4.8 du Devis, ADR-0041).
 *
 * <p>Chaque acte ({@code POST …/signature}, {@code /cosignature}, {@code /approbation}, {@code /refus})
 * exige une preuve d'identité fraîche, consommée par l'acte : la porte du transport la réclame
 * ({@code ActionsSensibles}, ADR-0025), et l'interface ouvre la boîte « Confirmez votre identité » avant de
 * rejouer le geste. Les droits, la portée et les règles se décident dans les cas d'utilisation. Un acte
 * qui heurte l'état du document répond 409.
 */
@RestController
public class SignaturesController {

    private final SignerLesDocuments signer;
    private final FileDesSignatures file;
    private final ConfigurerLesSignatures configurer;
    private final FournisseurContexte fournisseurContexte;

    public SignaturesController(SignerLesDocuments signer, FileDesSignatures file, ConfigurerLesSignatures configurer,
                                FournisseurContexte fournisseurContexte) {
        this.signer = signer;
        this.file = file;
        this.configurer = configurer;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record Refus(@NotNull(message = "Indiquez l'étape refusée : COSIGNATURE ou APPROBATION.") Etape etape,
                        @NotBlank(message = "Dites pourquoi vous refusez.")
                        @Size(max = ActeDeSignature.LONGUEUR_DU_MOTIF, message = "Un motif compte au plus 1000 caractères.")
                        String motif) {
    }

    /** Une étape du circuit (ADR-0173) : sa nature, son groupe (rôle ou équipe) et les signatures qu'elle attend. */
    public record NouvelleEtape(
            @NotNull(message = "Indiquez la nature de l'étape : COSIGNATURE ou APPROBATION.") Etape nature,
            @NotNull(message = "Indiquez à qui l'étape est confiée : ROLE ou EQUIPE.")
            @Pattern(regexp = "ROLE|EQUIPE", message = "Une étape est confiée à un rôle (ROLE) ou à une équipe (EQUIPE).")
            String groupe,
            @NotBlank(message = "Choisissez le rôle ou l'équipe de l'étape.")
            @Size(max = 40, message = "Un code de groupe compte au plus 40 caractères.") String code,
            @Min(value = 1, message = "Une étape attend au moins une signature.")
            @Max(value = EtapeDuCircuit.AU_PLUS, message = "Une étape attend au plus 10 signatures.")
            int signaturesRequises) {
    }

    /**
     * Une version de règle à publier (ADR-0041, ADR-0173).
     *
     * @param declinaison la déclinaison visée (type de plan); absente pour la règle générale du type
     * @param etapes      le circuit, dans son ordre; absent, la forme d'avant la matrice (cosignataire, approbateur)
     */
    public record NouvelleRegle(
            @NotBlank(message = "Choisissez le type de document.") String type,
            @Pattern(regexp = "\\*|[A-Za-z0-9][A-Za-z0-9-]{0,39}", message = "Déclinaison invalide.") String declinaison,
            @NotNull(message = "Indiquez la date d'entrée en vigueur.") LocalDate enVigueurLe,
            boolean signatureRequise,
            @Pattern(regexp = "[A-Z][A-Z0-9_]{1,39}", message = "Code de rôle invalide.") String roleCosignataire,
            @Pattern(regexp = "[A-Z][A-Z0-9_]{1,39}", message = "Code de rôle invalide.") String roleApprobateur,
            @Valid @Size(max = ExigencesDeSignature.AU_PLUS_D_ETAPES, message = "Un circuit compte au plus 10 étapes.")
            List<@NotNull(message = "Une étape ne peut pas être vide.") NouvelleEtape> etapes,
            @NotBlank(message = "Dites pourquoi la règle change.")
            @Size(max = 500, message = "Un motif compte au plus 500 caractères.") String motif) {
    }

    @GetMapping("/api/signatures/usagers/{usager}/documents/{type}/{document}")
    public VueDuDocument consulter(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                   @PathVariable String document) {
        return signer.consulter(contexte(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document));
    }

    /** Recalcule l'empreinte et fait vérifier chaque sceau par son fournisseur (ADR-0093); lecture, sans preuve fraîche. */
    @GetMapping("/api/signatures/usagers/{usager}/documents/{type}/{document}/verification")
    public VueDeLaVerification verifier(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                        @PathVariable String document) {
        return signer.verifier(contexte(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document));
    }

    @PostMapping("/api/signatures/usagers/{usager}/documents/{type}/{document}/signature")
    public VueDuDocument signer(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                @PathVariable String document) {
        return signer.signer(contexte(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document));
    }

    @PostMapping("/api/signatures/usagers/{usager}/documents/{type}/{document}/cosignature")
    public VueDuDocument cosigner(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                  @PathVariable String document) {
        return signer.cosigner(contexte(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document));
    }

    @PostMapping("/api/signatures/usagers/{usager}/documents/{type}/{document}/approbation")
    public VueDuDocument approuver(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                   @PathVariable String document) {
        return signer.approuver(contexte(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document));
    }

    @PostMapping("/api/signatures/usagers/{usager}/documents/{type}/{document}/refus")
    public VueDuDocument refuser(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable String type,
                                 @PathVariable String document, @Valid @RequestBody Refus refus) {
        return signer.refuser(contexte(requete), new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation(type, document), refus.etape(), refus.motif());
    }

    @GetMapping("/api/signatures/a-traiter")
    public List<VueATraiter> aTraiter(HttpServletRequest requete) {
        return file.aTraiter(contexte(requete));
    }

    @GetMapping("/api/signatures/regles")
    public VueDesRegles regles(HttpServletRequest requete) {
        return configurer.regles(contexte(requete));
    }

    @PostMapping("/api/signatures/regles")
    @ResponseStatus(HttpStatus.CREATED)
    public VueDesRegles publier(HttpServletRequest requete, @Valid @RequestBody NouvelleRegle regle) {
        List<ConfigurerLesSignatures.NouvelleEtape> etapes = regle.etapes() == null ? null : regle.etapes().stream()
                .map(etape -> new ConfigurerLesSignatures.NouvelleEtape(etape.nature(), etape.groupe(), etape.code(),
                        etape.signaturesRequises()))
                .toList();
        return configurer.publier(contexte(requete), new ConfigurerLesSignatures.NouvelleRegle(regle.type(),
                regle.declinaison(), regle.enVigueurLe(), regle.signatureRequise(), regle.roleCosignataire(),
                regle.roleApprobateur(), etapes, regle.motif()));
    }

    /** L'état du document a changé sous la personne : elle relit, rien n'est à corriger dans sa saisie. */
    @ExceptionHandler(ActeDeSignatureEnConflit.class)
    public ProblemDetail enConflit(ActeDeSignatureEnConflit conflit) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        probleme.setTitle("Document dans un autre état");
        probleme.setDetail(conflit.getMessage());
        return probleme;
    }

    /** Le fournisseur de signature ne répond pas : rien n'est consigné, la personne réessaie (ADR-0093). */
    @ExceptionHandler(SignatureElectroniqueIndisponible.class)
    public ProblemDetail indisponible(SignatureElectroniqueIndisponible indisponible) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        probleme.setTitle("Signature électronique indisponible");
        probleme.setDetail(indisponible.getMessage() + " Aucun acte n'a été consigné.");
        return probleme;
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
