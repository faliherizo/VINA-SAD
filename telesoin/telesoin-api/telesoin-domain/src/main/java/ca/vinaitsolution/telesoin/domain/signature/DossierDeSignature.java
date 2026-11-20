package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * La signature d'un document clinique et ce qui la suit : cosignature et approbation, selon la règle en
 * vigueur le jour où l'auteur a signé (critère 4.8 du Devis, ADR-0041).
 *
 * <p>Le dossier naît de la signature de l'auteur, qui fige le document : son empreinte SHA-256 est
 * conservée, et chaque décision suivante vérifie que le contenu relu est toujours celui-là. La règle
 * appliquée est figée au même moment — une règle publiée après coup ne change pas ce qu'on attendait de
 * ce document. Chaque acte s'ajoute; aucun ne se retire ni ne se modifie. Un refus clôt le circuit : le
 * document se corrige alors par ajout, jamais par une nouvelle décision sur le même contenu.
 */
public final class DossierDeSignature {

    private final Signe document;
    private final RegleAppliquee regle;
    private final List<ActeDeSignature> actes;

    /** Le document tel qu'il a été signé. */
    public record Signe(UUID identifiant, DocumentSignable.Reference reference, IdentifiantEtablissement etablissement,
                        IdentifiantUsager usager, String auteur, String titre, EmpreinteDuContenu empreinte) {

        public Signe {
            Objects.requireNonNull(identifiant, "identifiant");
            Objects.requireNonNull(reference, "référence");
            Objects.requireNonNull(empreinte, "empreinte");
            if (etablissement == null || usager == null || auteur == null || titre == null) {
                throw new RegleMetierViolee("Un document signé porte son établissement, son usager, son auteur et son titre.");
            }
        }
    }

    /** La règle figée à la signature : son rang (0 quand aucune n'était publiée) et ce qu'elle exigeait. */
    public record RegleAppliquee(int version, ExigencesDeSignature exigences) {

        public RegleAppliquee {
            Objects.requireNonNull(exigences, "exigences");
            if (version < 0) {
                throw new RegleMetierViolee("Le rang d'une règle n'est jamais négatif.");
            }
        }

        public static RegleAppliquee de(Optional<RegleDeSignature> regle) {
            return regle.map(enVigueur -> new RegleAppliquee(enVigueur.version(), enVigueur.exigences()))
                    .orElse(new RegleAppliquee(0, ExigencesDeSignature.AUCUNE));
        }
    }

    private DossierDeSignature(Signe document, RegleAppliquee regle, List<ActeDeSignature> actes) {
        this.document = Objects.requireNonNull(document, "document");
        this.regle = Objects.requireNonNull(regle, "règle");
        this.actes = List.copyOf(actes);
        if (this.actes.isEmpty() || this.actes.get(0).etape() != Etape.SIGNATURE) {
            throw new RegleMetierViolee("Un dossier de signature commence par la signature de l'auteur.");
        }
    }

    /** L'auteur signe son document : le contenu et la règle du jour sont figés. */
    public static DossierDeSignature signer(UUID identifiant, DocumentSignable document, RegleAppliquee regle,
                                            Intervenant auteur, Instant le, UUID acte) {
        if (!auteur.identifiant().equals(document.auteur())) {
            throw new AccesRefuse("Seul l'auteur d'un document le signe; vous pouvez le cosigner ou l'approuver si "
                    + "la règle vous le demande.");
        }
        Signe signe = new Signe(identifiant, document.reference(), document.etablissement(), document.usager(),
                document.auteur(), document.titre(), document.empreinte());
        return new DossierDeSignature(signe, regle, List.of(new ActeDeSignature(acte, Etape.SIGNATURE,
                Issue.ACCORDEE, auteur.commeAuteur(), le, Optional.empty())));
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static DossierDeSignature reconstituer(Signe document, RegleAppliquee regle, List<ActeDeSignature> actes) {
        return new DossierDeSignature(document, regle, actes);
    }

    public DossierDeSignature cosigner(Intervenant intervenant, EmpreinteDuContenu actuelle, Instant le, UUID acte) {
        return decider(Etape.COSIGNATURE, intervenant, actuelle, new ActeDeSignature(acte, Etape.COSIGNATURE,
                Issue.ACCORDEE, signataire(Etape.COSIGNATURE, intervenant), le, Optional.empty()));
    }

    public DossierDeSignature approuver(Intervenant intervenant, EmpreinteDuContenu actuelle, Instant le, UUID acte) {
        return decider(Etape.APPROBATION, intervenant, actuelle, new ActeDeSignature(acte, Etape.APPROBATION,
                Issue.ACCORDEE, signataire(Etape.APPROBATION, intervenant), le, Optional.empty()));
    }

    /** Refuse de cosigner ou d'approuver, motif à l'appui : le circuit se clôt. */
    public DossierDeSignature refuser(Etape etape, Intervenant intervenant, EmpreinteDuContenu actuelle, Instant le,
                                      UUID acte, String motif) {
        if (etape == Etape.SIGNATURE) {
            throw new RegleMetierViolee("Seules une cosignature ou une approbation se refusent.");
        }
        return decider(etape, intervenant, actuelle, new ActeDeSignature(acte, etape, Issue.REFUSEE,
                signataire(etape, intervenant), le, Optional.ofNullable(motif)));
    }

    private DossierDeSignature decider(Etape etape, Intervenant intervenant, EmpreinteDuContenu actuelle,
                                       ActeDeSignature acte) {
        if (!estIntegre(actuelle)) {
            throw new ActeDeSignatureEnConflit("Le contenu de ce document n'est plus celui qui a été signé : "
                    + "aucune décision ne peut s'y ajouter.");
        }
        List<ActeDeSignature> suite = new ArrayList<>(actes);
        suite.add(acte);
        return new DossierDeSignature(document, regle, suite);
    }

    /** Le signataire au titre du rôle exigé, une fois vérifié que l'étape est la suivante et lui revient. */
    private Signataire signataire(Etape etape, Intervenant intervenant) {
        String role = regle.exigences().roleExigePour(etape).orElseThrow(() -> new RegleMetierViolee(
                "La règle de ce document n'exige aucune %s.".formatted(nom(etape))));
        exigerLaSuite(etape);
        if (intervenant.identifiant().equals(document.auteur())) {
            throw new AccesRefuse("L'auteur ne cosigne ni n'approuve son propre document.");
        }
        return intervenant.auTitreDe(intervenant.role(role).orElseThrow(() -> new AccesRefuse(
                "La %s de ce document revient au rôle « %s », que vous ne tenez pas.".formatted(nom(etape), role))));
    }

    private void exigerLaSuite(Etape etape) {
        if (etat() == EtatDeSignature.REFUSE) {
            throw new ActeDeSignatureEnConflit("Ce document a été refusé : il se corrige par ajout, non par une "
                    + "nouvelle décision.");
        }
        if (actes.stream().anyMatch(acte -> acte.etape() == etape)) {
            throw new ActeDeSignatureEnConflit("La %s de ce document est déjà donnée.".formatted(nom(etape)));
        }
        if (etapeAttendue().filter(etape::equals).isEmpty()) {
            throw new RegleMetierViolee("L'approbation de ce document attend d'abord sa cosignature.");
        }
    }

    private static String nom(Etape etape) {
        return etape == Etape.COSIGNATURE ? "cosignature" : "approbation";
    }

    /** Vrai si le contenu relu est bien celui qui a été signé. */
    public boolean estIntegre(EmpreinteDuContenu actuelle) {
        return document.empreinte().equals(actuelle);
    }

    public EtatDeSignature etat() {
        if (actes.stream().anyMatch(acte -> !acte.estAccordee())) {
            return EtatDeSignature.REFUSE;
        }
        if (regle.exigences().roleCosignataire().isPresent() && !accordee(Etape.COSIGNATURE)) {
            return EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE;
        }
        if (regle.exigences().roleApprobateur().isPresent() && !accordee(Etape.APPROBATION)) {
            return EtatDeSignature.EN_ATTENTE_D_APPROBATION;
        }
        return EtatDeSignature.SIGNE;
    }

    /** L'étape a reçu son acte; un refus aurait déjà rendu le dossier refusé, avant cette question. */
    private boolean accordee(Etape etape) {
        return actes.stream().anyMatch(acte -> acte.etape() == etape);
    }

    /** L'étape qui reste à décider, s'il en reste une. */
    public Optional<Etape> etapeAttendue() {
        return switch (etat()) {
            case EN_ATTENTE_DE_COSIGNATURE -> Optional.of(Etape.COSIGNATURE);
            case EN_ATTENTE_D_APPROBATION -> Optional.of(Etape.APPROBATION);
            default -> Optional.empty();
        };
    }

    /** Le rôle qu'exige l'étape attendue, s'il en reste une. */
    public Optional<String> roleAttendu() {
        return etapeAttendue().flatMap(regle.exigences()::roleExigePour);
    }

    /** L'étape que cette personne peut décider maintenant : la suivante, si elle n'est pas l'auteur et tient le rôle. */
    public Optional<Etape> etapeOuverteA(Intervenant intervenant) {
        return etapeAttendue()
                .filter(etape -> !intervenant.identifiant().equals(document.auteur()))
                .filter(etape -> roleAttendu().flatMap(intervenant::role).isPresent());
    }

    public Signe document() {
        return document;
    }

    public RegleAppliquee regle() {
        return regle;
    }

    public List<ActeDeSignature> actes() {
        return actes;
    }

    /** Le dernier acte ajouté : celui que le dépôt doit consigner. */
    public ActeDeSignature dernierActe() {
        return actes.get(actes.size() - 1);
    }
}
