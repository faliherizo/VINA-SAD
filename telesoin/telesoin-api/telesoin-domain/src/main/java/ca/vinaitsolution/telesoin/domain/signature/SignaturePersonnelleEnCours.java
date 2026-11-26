package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Une signature personnelle ouverte chez le fournisseur et pas encore consignée dans Télésoin (ADR-0126).
 *
 * <p>Elle retient ce qui a été demandé — document, étape, empreinte, personne, niveau et preuve d'authentification
 * attestée — pour que la conclusion ne consigne que cela : la même personne, la même étape, la même empreinte. Son
 * état suit le fournisseur, puis se clôt : une signature conclue, refusée, expirée ou annulée ne change plus.
 */
public record SignaturePersonnelleEnCours(EnveloppeDeSignature enveloppe, String fournisseur,
                                          IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                          Demande demande, Etat etat, Instant ouverteLe, Optional<Instant> close) {

    /** Les états d'une signature personnelle; seuls {@code EN_COURS} et {@code SIGNEE} attendent encore. */
    public enum Etat {
        EN_COURS, SIGNEE, CONCLUE, REFUSEE, EXPIREE, ANNULEE;

        boolean estFinal() {
            return this != EN_COURS && this != SIGNEE;
        }
    }

    /** Ce qui a été demandé au fournisseur. */
    public record Demande(DocumentSignable.Reference reference, Etape etape, EmpreinteDuContenu empreinte,
                          String intervenant, NiveauDeSignature niveau, PreuveDAuthentification authentification) {

        public Demande {
            Objects.requireNonNull(reference, "reference");
            Objects.requireNonNull(etape, "etape");
            Objects.requireNonNull(empreinte, "empreinte");
            Objects.requireNonNull(intervenant, "intervenant");
            Objects.requireNonNull(niveau, "niveau");
            Objects.requireNonNull(authentification, "authentification");
        }
    }

    public SignaturePersonnelleEnCours {
        Objects.requireNonNull(enveloppe, "enveloppe");
        Objects.requireNonNull(fournisseur, "fournisseur");
        Objects.requireNonNull(etablissement, "etablissement");
        Objects.requireNonNull(usager, "usager");
        Objects.requireNonNull(demande, "demande");
        Objects.requireNonNull(etat, "etat");
        Objects.requireNonNull(ouverteLe, "ouverteLe");
        close = Objects.requireNonNullElse(close, Optional.<Instant>empty());
    }

    public static SignaturePersonnelleEnCours ouverte(EnveloppeDeSignature enveloppe, String fournisseur,
                                                      DocumentSignable document, Demande demande, Instant le) {
        return new SignaturePersonnelleEnCours(enveloppe, fournisseur, document.etablissement(), document.usager(),
                demande, Etat.EN_COURS, le, Optional.empty());
    }

    /** Seule la personne qui l'a ouverte la conclut ou l'annule. */
    public void exigerLaPersonne(String intervenant) {
        if (!demande.intervenant().equals(intervenant)) {
            throw new AccesRefuse("refus.domaine.signature.autre-personne",
                    "Cette signature personnelle a été ouverte par une autre personne.");
        }
    }

    /** Une signature close ne se conclut plus. */
    public void exigerEnAttente() {
        if (etat.estFinal()) {
            throw new ActeDeSignatureEnConflit("Cette signature personnelle est close (%s) : ouvrez-en une autre."
                    .formatted(etat.name().toLowerCase(java.util.Locale.ROOT)));
        }
    }

    public boolean estEnAttente() {
        return !etat.estFinal();
    }

    /**
     * L'état que dit le fournisseur. Une signature close n'en change plus : un événement en retard ne rouvre rien. Une
     * signature déjà signée ne revient pas « en cours ».
     */
    public SignaturePersonnelleEnCours selon(IssueDeSignaturePersonnelle.Statut statut, Instant le) {
        if (etat.estFinal() || statut == IssueDeSignaturePersonnelle.Statut.EN_COURS
                || etat == Etat.SIGNEE && statut == IssueDeSignaturePersonnelle.Statut.SIGNEE) {
            return this;
        }
        Etat suivant = Etat.valueOf(statut.name());
        return new SignaturePersonnelleEnCours(enveloppe, fournisseur, etablissement, usager, demande, suivant, ouverteLe,
                suivant.estFinal() ? Optional.of(le) : Optional.empty());
    }

    /** L'acte est consigné : la signature personnelle est close. */
    public SignaturePersonnelleEnCours conclue(Instant le) {
        exigerEnAttente();
        return new SignaturePersonnelleEnCours(enveloppe, fournisseur, etablissement, usager, demande, Etat.CONCLUE,
                ouverteLe, Optional.of(le));
    }

    /** La preuve à conserver avec l'acte : ce que le fournisseur atteste, et ce que Télésoin lui a attesté. */
    public PreuveDeSignaturePersonnelle preuve(IssueDeSignaturePersonnelle.SignatureRecueillie signature) {
        return new PreuveDeSignaturePersonnelle(fournisseur, enveloppe, signature.signataire(), demande.niveau(),
                demande.authentification(), signature.signeeLe());
    }
}
