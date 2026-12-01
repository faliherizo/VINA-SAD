package ca.vinaitsolution.telesoin.domain.parc;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Appareil du parc, suivi de son entrée en stock à sa sortie.
 *
 * <p>Décision d'architecture AD-19 : le contexte {@code parc} ne connaît ni mesure ni alerte. Le lien
 * avec le clinique passe par un seul objet, l'appariement appareil ↔ usager. Logistique et clinique
 * évoluent à des rythmes différents et sont opérées par des personnes différentes — possiblement un
 * partenaire, comme l'annonce le document 3 de la réponse : les mêler produirait un couplage que le
 * partenariat rendrait ingérable.
 *
 * <p>Le <strong>compteur de réattributions</strong> matérialise l'exigence de la section 12 : savoir
 * combien de fois un appareil a servi renseigne autant sur l'usure du parc que sur l'efficacité de la
 * logistique.
 */
public final class Appareil {

    private final String numeroDeSerie;
    private final IdentifiantEtablissement etablissement;
    private final FamilleAppareil famille;
    private final String modele;
    private final Instant entreEnParcA;

    private EtatAppareil etat;
    private IdentifiantUsager usagerCourant;
    private Instant attribueA;
    private String motifDuDernierChangement;
    private int reattributions;

    private Appareil(String numeroDeSerie, IdentifiantEtablissement etablissement,
                     FamilleAppareil famille, String modele, Instant entreEnParcA) {
        if (numeroDeSerie == null || numeroDeSerie.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.parc.numero-serie-appareil-obligatoire",
                    "Le numéro de série de l'appareil est obligatoire.");
        }
        this.numeroDeSerie = numeroDeSerie.trim().toUpperCase();
        this.etablissement = Objects.requireNonNull(etablissement);
        this.famille = Objects.requireNonNull(famille);
        this.modele = modele;
        this.entreEnParcA = Objects.requireNonNull(entreEnParcA);
        this.etat = EtatAppareil.EN_STOCK;
    }

    public static Appareil entrerEnParc(String numeroDeSerie, IdentifiantEtablissement etablissement,
                                        FamilleAppareil famille, String modele, Instant maintenant) {
        return new Appareil(numeroDeSerie, etablissement, famille, modele, maintenant);
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static Appareil reconstituer(String numeroDeSerie, IdentifiantEtablissement etablissement,
                                        FamilleAppareil famille, String modele, Instant entreEnParcA,
                                        EtatPersisteAppareil etatPersiste) {
        Appareil appareil = new Appareil(numeroDeSerie, etablissement, famille, modele, entreEnParcA);
        appareil.etat = etatPersiste.etat();
        appareil.usagerCourant = etatPersiste.usagerCourant();
        appareil.attribueA = etatPersiste.attribueA();
        appareil.motifDuDernierChangement = etatPersiste.motif();
        appareil.reattributions = etatPersiste.reattributions();
        return appareil;
    }

    /** Instantané de l'état, pour la reconstitution. */
    public record EtatPersisteAppareil(EtatAppareil etat, IdentifiantUsager usagerCourant,
                                       Instant attribueA, String motif, int reattributions) {
    }

    public void attribuer(IdentifiantUsager usager, Instant maintenant) {
        exigerTransition(EtatAppareil.ATTRIBUE);
        if (usager == null) {
            throw new RegleMetierViolee("refus.domaine.parc.appareil-attribue-toujours-usager-identifie",
                    "Un appareil s'attribue toujours à un usager identifié.");
        }
        etat = EtatAppareil.ATTRIBUE;
        usagerCourant = usager;
        attribueA = maintenant;
        reattributions++;
        motifDuDernierChangement = "Attribution";
    }

    /** Première transmission reçue : l'appareil est effectivement en service au domicile. */
    public void activer(Instant maintenant) {
        exigerTransition(EtatAppareil.ACTIF);
        etat = EtatAppareil.ACTIF;
        motifDuDernierChangement = "Première transmission reçue";
    }

    public void signalerUnDefaut(String motif, Instant maintenant) {
        exigerTransition(EtatAppareil.EN_DEFAUT);
        etat = EtatAppareil.EN_DEFAUT;
        motifDuDernierChangement = motif;
    }

    public void demanderLaRecuperation(String motif, Instant maintenant) {
        exigerTransition(EtatAppareil.EN_RECUPERATION);
        etat = EtatAppareil.EN_RECUPERATION;
        motifDuDernierChangement = motif;
    }

    /**
     * Récupéré et mis en désinfection. L'appariement à l'usager est rompu ici : les mesures déjà
     * enregistrées restent rattachées à lui, mais l'appareil ne lui appartient plus.
     */
    public void mettreEnDesinfection(Instant maintenant) {
        exigerTransition(EtatAppareil.EN_DESINFECTION);
        etat = EtatAppareil.EN_DESINFECTION;
        usagerCourant = null;
        attribueA = null;
        motifDuDernierChangement = "Désinfection";
    }

    public void remettreEnStock(Instant maintenant) {
        exigerTransition(EtatAppareil.EN_STOCK);
        etat = EtatAppareil.EN_STOCK;
        usagerCourant = null;
        attribueA = null;
        motifDuDernierChangement = "Remise en circulation";
    }

    public void declarerPerdu(String motif, Instant maintenant) {
        exigerTransition(EtatAppareil.PERDU);
        etat = EtatAppareil.PERDU;
        motifDuDernierChangement = motif;
    }

    public void retirer(String motif, Instant maintenant) {
        exigerTransition(EtatAppareil.RETIRE);
        etat = EtatAppareil.RETIRE;
        usagerCourant = null;
        motifDuDernierChangement = motif;
    }

    /** L'appareil produit-il un paramètre attendu par ce protocole ? */
    public boolean produit(ca.vinaitsolution.telesoin.domain.protocole.Parametre parametre) {
        return famille.parametresProduits().contains(parametre);
    }

    private void exigerTransition(EtatAppareil cible) {
        if (!etat.peutAllerVers(cible)) {
            throw new RegleMetierViolee("refus.domaine.parc.transition-appareil-interdite",
                    "Transition d'appareil interdite : {{etat}} -> {{cible}}.",
                    ParametreDeRefus.texte("etat", String.valueOf(etat)),
                    ParametreDeRefus.texte("cible", String.valueOf(cible)));
        }
    }

    public String numeroDeSerie() {
        return numeroDeSerie;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public FamilleAppareil famille() {
        return famille;
    }

    public String modele() {
        return modele;
    }

    public Instant entreEnParcA() {
        return entreEnParcA;
    }

    public EtatAppareil etat() {
        return etat;
    }

    public Optional<IdentifiantUsager> usagerCourant() {
        return Optional.ofNullable(usagerCourant);
    }

    public Optional<Instant> attribueA() {
        return Optional.ofNullable(attribueA);
    }

    public Optional<String> motifDuDernierChangement() {
        return Optional.ofNullable(motifDuDernierChangement);
    }

    public int reattributions() {
        return reattributions;
    }
}
