package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * La demande d'accès au portail que l'usager fait lui-même (US-650, ADR-0244, décision du 2026-12-12). Elle n'ouvre
 * aucun compte et n'envoie rien d'elle-même : elle attend dans la file de l'établissement qu'une concordance unique la
 * fasse accepter, ou qu'une intervenante la rapproche d'une fiche ou la rejette. Elle ne porte que ce que l'usager a
 * saisi — prénom, nom, date de naissance, courriel, accord explicite —, et rien du dossier.
 *
 * <p>Échue au bout du délai de l'établissement, elle ne se traite plus et s'épure.
 */
public final class DemandeDAccesAuPortail {

    private final UUID identifiant;
    private final IdentifiantEtablissement etablissement;
    private final Saisie saisie;
    private final Reception reception;
    private EtatDeLaDemandeDAcces etat;
    private Instant examineeA;
    private Traitement traitement;

    /** Ce que l'usager a saisi, accord explicite compris : le formulaire refuse la demande sans lui. */
    public record Saisie(IdentiteDeclaree identite, CourrielDeclare courriel, LangueDeLInvitation langue) {

        public Saisie {
            if (identite == null || courriel == null || langue == null) {
                throw DemandeDAccesInvalide.identite();
            }
        }
    }

    /** Quand la demande est arrivée, et quand elle échoit. */
    public record Reception(Instant recueA, Instant echeance) {

        public Reception {
            Objects.requireNonNull(recueA);
            Objects.requireNonNull(echeance);
        }
    }

    /**
     * Ce qu'il en est advenu : qui l'a traitée et quand, la fiche rapprochée si elle est acceptée, le motif si elle
     * est rejetée.
     */
    public record Traitement(Instant traiteeA, String traiteePar, IdentifiantUsager usager, MotifDeRejet motif) {
    }

    /** L'état persistant : état, examen automatique, traitement (nul tant qu'elle attend). */
    public record Suivi(EtatDeLaDemandeDAcces etat, Instant examineeA, Traitement traitement) {

        public Suivi {
            Objects.requireNonNull(etat);
        }

        static Suivi enAttente() {
            return new Suivi(EtatDeLaDemandeDAcces.EN_ATTENTE, null, null);
        }
    }

    private DemandeDAccesAuPortail(UUID identifiant, IdentifiantEtablissement etablissement, Saisie saisie,
                                   Reception reception, Suivi suivi) {
        if (identifiant == null || etablissement == null || saisie == null || reception == null) {
            throw DemandeDAccesInvalide.sansDestination();
        }
        this.identifiant = identifiant;
        this.etablissement = etablissement;
        this.saisie = saisie;
        this.reception = reception;
        this.etat = suivi.etat();
        this.examineeA = suivi.examineeA();
        this.traitement = suivi.traitement();
    }

    /** Une demande reçue maintenant, qui échoit au bout du délai de l'établissement. */
    public static DemandeDAccesAuPortail recevoir(UUID identifiant, IdentifiantEtablissement etablissement,
                                                  Saisie saisie, Instant maintenant, DelaiDesDemandesDAcces delai) {
        return new DemandeDAccesAuPortail(identifiant, etablissement, saisie,
                new Reception(maintenant, maintenant.plus(delai.duree())), Suivi.enAttente());
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. */
    public static DemandeDAccesAuPortail reconstituer(UUID identifiant, IdentifiantEtablissement etablissement,
                                                      Saisie saisie, Reception reception, Suivi suivi) {
        return new DemandeDAccesAuPortail(identifiant, etablissement, saisie, reception, suivi);
    }

    /**
     * La fiche qui concorde, s'il y en a exactement une parmi ces fiches nées le même jour, et que le courriel saisi
     * est celui de la fiche. Deux homonymes nés le même jour, ou un courriel différent : la demande attend une
     * intervenante.
     */
    public Optional<Usager> ficheConcordante(List<Usager> neesLeMemeJour) {
        List<Usager> concordantes = neesLeMemeJour.stream()
                .filter(fiche -> saisie.identite().concordeAvec(fiche)).toList();
        if (concordantes.size() != 1) {
            return Optional.empty();
        }
        return Optional.of(concordantes.getFirst()).filter(fiche -> saisie.courriel().estCeluiDe(fiche.courriel()));
    }

    /** Vrai si la concordance automatique doit encore l'examiner. */
    public boolean estAExaminer(Instant maintenant) {
        return examineeA == null && estEnAttenteA(maintenant);
    }

    /** La concordance automatique l'a examinée : elle ne la reprendra pas. */
    public void marquerExaminee(Instant maintenant) {
        examineeA = maintenant;
    }

    /** Vrai si elle attend encore, non échue, à cet instant. */
    public boolean estEnAttenteA(Instant instant) {
        return etat == EtatDeLaDemandeDAcces.EN_ATTENTE && instant.isBefore(reception.echeance());
    }

    /** Acceptée : l'accord est consigné et l'invitation est partie pour cette fiche. */
    public void accepter(IdentifiantUsager usager, String par, Instant maintenant) {
        exigerEnAttente(maintenant);
        etat = EtatDeLaDemandeDAcces.ACCEPTEE;
        traitement = new Traitement(maintenant, Objects.requireNonNull(par), Objects.requireNonNull(usager), null);
    }

    /** Rejetée par une intervenante, pour ce motif. */
    public void rejeter(MotifDeRejet motif, String par, Instant maintenant) {
        exigerEnAttente(maintenant);
        etat = EtatDeLaDemandeDAcces.REJETEE;
        traitement = new Traitement(maintenant, Objects.requireNonNull(par), null, Objects.requireNonNull(motif));
    }

    private void exigerEnAttente(Instant maintenant) {
        if (!estEnAttenteA(maintenant)) {
            throw new DemandeDAccesDejaTraitee();
        }
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public Saisie saisie() {
        return saisie;
    }

    public Reception reception() {
        return reception;
    }

    public Suivi suivi() {
        return new Suivi(etat, examineeA, traitement);
    }
}
