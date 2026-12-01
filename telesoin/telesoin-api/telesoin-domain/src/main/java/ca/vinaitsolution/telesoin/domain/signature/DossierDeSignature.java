package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * La signature d'un document clinique et ce qui la suit : le circuit de cosignatures et d'approbations, par
 * groupes et dans l'ordre, selon la règle en vigueur le jour où l'auteur a signé (critère 4.8 du Devis, ADR-0041;
 * addenda 1 Q18 et Q25, ADR-0173).
 *
 * <p>Le dossier naît de la signature de l'auteur, qui fige le document : son empreinte SHA-256 est
 * conservée, et chaque décision suivante vérifie que le contenu relu est toujours celui-là. La règle
 * appliquée est figée au même moment — une règle publiée après coup ne change pas ce qu'on attendait de
 * ce document. Chaque acte s'ajoute; aucun ne se retire ni ne se modifie. Une étape ne s'ouvre que lorsque la
 * précédente a reçu toutes ses signatures, chacune d'une personne distincte du groupe; une même personne ne compte
 * qu'une fois dans le circuit.
 *
 * <p><strong>Remise à zéro</strong> (ADR-0173). Un refus — c'est aussi le retour à l'auteur, motif à l'appui —
 * interrompt le circuit : aucune étape ne s'ouvre plus sur ce contenu. Le document se corrige par ajout (une
 * nouvelle version de plan), qui est un autre document : son dossier repart de la signature de son auteur et de la
 * première étape, sous la règle en vigueur ce jour-là. Les signatures données sur l'ancien contenu restent à son
 * dossier et ne sont jamais reportées sur le nouveau.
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
                throw new RegleMetierViolee("refus.domaine.signature.document-signe-porte-etablissement-usager-auteur-titre",
                        "Un document signé porte son établissement, son usager, son auteur et son titre.");
            }
        }
    }

    /** La règle figée à la signature : son rang (0 quand aucune n'était publiée) et ce qu'elle exigeait. */
    public record RegleAppliquee(int version, ExigencesDeSignature exigences) {

        public RegleAppliquee {
            Objects.requireNonNull(exigences, "exigences");
            if (version < 0) {
                throw new RegleMetierViolee("refus.domaine.signature.rang-regle-jamais-negatif",
                        "Le rang d'une règle n'est jamais négatif.");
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
            throw new RegleMetierViolee("refus.domaine.signature.dossier-signature-commence-signature-auteur",
                    "Un dossier de signature commence par la signature de l'auteur.");
        }
    }

    /** L'auteur signe son document : le contenu et la règle du jour sont figés. */
    public static DossierDeSignature signer(UUID identifiant, DocumentSignable document, RegleAppliquee regle,
                                            Intervenant auteur, Instant le, UUID acte) {
        if (!auteur.identifiant().equals(document.auteur())) {
            throw new AccesRefuse("refus.domaine.signature.seul-auteur-document-signe-vous-pouvez-cosigner",
                    "Seul l'auteur d'un document le signe; vous pouvez le cosigner ou l'approuver si "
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
            throw new RegleMetierViolee("refus.domaine.signature.seules-cosignature-approbation-refusent",
                    "Seules une cosignature ou une approbation se refusent.");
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

    /** Le signataire au titre du groupe de l'étape en cours, une fois vérifié que l'étape est de cette nature et lui revient. */
    private Signataire signataire(Etape nature, Intervenant intervenant) {
        EtapeDuCircuit etape = exigerLaSuite(nature);
        if (intervenant.identifiant().equals(document.auteur())) {
            throw new AccesRefuse("refus.domaine.signature.auteur-cosigne-ni-approuve-propre-document",
                    "L'auteur ne cosigne ni n'approuve son propre document.");
        }
        if (aDejaSigne(intervenant)) {
            throw new ActeDeSignatureEnConflit("Vous avez déjà décidé d'une étape de ce document : une même personne "
                    + "ne compte qu'une fois dans son circuit.");
        }
        return etape.groupe().signataire(intervenant, nature);
    }

    /** L'étape en cours, si elle est de cette nature; sinon, pourquoi elle ne peut pas se décider maintenant. */
    private EtapeDuCircuit exigerLaSuite(Etape nature) {
        if (!regle.exigences().exige(nature)) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.etape-non-exigee",
                    "La règle de ce document n'exige aucune {{etape}}.", ParametreDeRefus.texte("etape", Etape.nom(nature)));
        }
        if (etat() == EtatDeSignature.REFUSE) {
            throw new ActeDeSignatureEnConflit("Ce document a été refusé : il se corrige par ajout, non par une "
                    + "nouvelle décision.");
        }
        EtapeDuCircuit enCours = etapeEnCours().orElseThrow(() -> new ActeDeSignatureEnConflit(
                "La %s de ce document est déjà donnée.".formatted(Etape.nom(nature))));
        if (enCours.nature() != nature && resteAVenir(nature, enCours)) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.etape-precedente",
                    "Ce document attend d'abord sa {{attendue}}, à l'étape {{rang}} du circuit.",
                    ParametreDeRefus.texte("attendue", Etape.nom(enCours.nature())),
                    ParametreDeRefus.nombre("rang", enCours.rang()));
        }
        if (enCours.nature() != nature) {
            throw new ActeDeSignatureEnConflit("La %s de ce document est déjà donnée.".formatted(Etape.nom(nature)));
        }
        return enCours;
    }

    /** Vrai si une étape de cette nature reste à venir après l'étape en cours. */
    private boolean resteAVenir(Etape nature, EtapeDuCircuit enCours) {
        return regle.exigences().etapes().stream()
                .anyMatch(etape -> etape.rang() > enCours.rang() && etape.nature() == nature);
    }

    /** Vrai si cette personne a déjà fait un acte sur ce dossier, quel qu'il soit. */
    private boolean aDejaSigne(Intervenant intervenant) {
        return actes.stream().anyMatch(acte -> acte.signataire().identifiant().equals(intervenant.identifiant()));
    }

    /** Vrai si le contenu relu est bien celui qui a été signé. */
    public boolean estIntegre(EmpreinteDuContenu actuelle) {
        return document.empreinte().equals(actuelle);
    }

    public EtatDeSignature etat() {
        if (estRefuse()) {
            return EtatDeSignature.REFUSE;
        }
        return etapeEnCours().map(etape -> etape.nature() == Etape.COSIGNATURE
                ? EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE : EtatDeSignature.EN_ATTENTE_D_APPROBATION)
                .orElse(EtatDeSignature.SIGNE);
    }

    private boolean estRefuse() {
        return actes.stream().anyMatch(acte -> !acte.estAccordee());
    }

    /** Les signatures accordées après celle de l'auteur : elles remplissent les étapes du circuit dans l'ordre. */
    private int accordeesApresLAuteur() {
        return (int) actes.stream().skip(1).filter(ActeDeSignature::estAccordee).count();
    }

    /**
     * L'étape ouverte : la première qui n'a pas reçu toutes ses signatures. Chaque acte n'étant accepté que pour
     * l'étape ouverte, les signatures accordées remplissent les étapes dans leur ordre; aucune n'est ouverte une fois
     * le circuit complet, ou dès qu'un refus l'a interrompu.
     */
    public Optional<EtapeDuCircuit> etapeEnCours() {
        if (estRefuse()) {
            return Optional.empty();
        }
        int reste = accordeesApresLAuteur();
        for (EtapeDuCircuit etape : regle.exigences().etapes()) {
            if (reste < etape.signaturesRequises()) {
                return Optional.of(etape);
            }
            reste -= etape.signaturesRequises();
        }
        return Optional.empty();
    }

    /** Les signatures que cette étape a reçues, de 0 à celles qu'elle attend. */
    public int obtenuesA(EtapeDuCircuit etape) {
        int avant = regle.exigences().etapes().stream().filter(precedente -> precedente.rang() < etape.rang())
                .mapToInt(EtapeDuCircuit::signaturesRequises).sum();
        return Math.clamp(accordeesApresLAuteur() - (long) avant, 0, etape.signaturesRequises());
    }

    /** Le rang de l'étape à laquelle cet acte du dossier a été fait : 0 pour la signature de l'auteur. */
    public int rangDe(ActeDeSignature acte) {
        int position = actes.indexOf(acte);
        if (position <= 0) {
            return 0;
        }
        int reste = (int) actes.subList(1, position).stream().filter(ActeDeSignature::estAccordee).count();
        for (EtapeDuCircuit etape : regle.exigences().etapes()) {
            if (reste < etape.signaturesRequises()) {
                return etape.rang();
            }
            reste -= etape.signaturesRequises();
        }
        return regle.exigences().etapes().size();
    }

    /** La nature de l'étape qui reste à décider, s'il en reste une. */
    public Optional<Etape> etapeAttendue() {
        return etapeEnCours().map(EtapeDuCircuit::nature);
    }

    /** Le groupe à qui l'étape ouverte revient, s'il en reste une. */
    public Optional<GroupeDeSignataires> groupeAttendu() {
        return etapeEnCours().map(EtapeDuCircuit::groupe);
    }

    /** Le code du groupe (rôle ou équipe) de l'étape ouverte, s'il en reste une. */
    public Optional<String> roleAttendu() {
        return groupeAttendu().map(GroupeDeSignataires::code);
    }

    /**
     * L'étape que cette personne peut décider maintenant : celle qui est ouverte, si elle n'est pas l'auteur, n'a pas
     * déjà signé ce document et fait partie du groupe.
     */
    public Optional<Etape> etapeOuverteA(Intervenant intervenant) {
        return etapeEnCours()
                .filter(etape -> !intervenant.identifiant().equals(document.auteur()))
                .filter(etape -> !aDejaSigne(intervenant))
                .filter(etape -> etape.groupe().comprend(intervenant))
                .map(EtapeDuCircuit::nature);
    }

    /** L'ordre de l'acte le plus récent dans le dossier : 0 pour la signature de l'auteur, puis 1, 2… */
    public int ordreDuDernierActe() {
        return actes.size() - 1;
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
