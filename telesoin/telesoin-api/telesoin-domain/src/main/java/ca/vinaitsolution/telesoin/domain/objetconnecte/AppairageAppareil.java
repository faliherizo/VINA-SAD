package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Appairage d'un appareil à un usager : qui reçoit les mesures de quel appareil, et depuis quand.
 *
 * <p>C'est le pivot de toute l'ingestion. Une trame ne porte que le numéro de série de l'appareil —
 * jamais l'identité de l'usager, et c'est heureux : un appareil qui connaîtrait son porteur serait
 * un appareil dont la perte divulgue une identité.
 *
 * <p>Deux règles, et elles portent tout le reste :
 *
 * <ul>
 *   <li>un appareil n'a <strong>qu'un seul appairage actif</strong>. Sans cela, une mesure prise
 *       après une réattribution mal close se rangerait au dossier du précédent usager — un incident
 *       de confidentialité qui ne se découvre qu'en relisant les dossiers ;</li>
 *   <li>l'appairage porte une <strong>date de fin</strong> plutôt que d'être supprimé. Les mesures
 *       reçues pendant sa validité restent ainsi attribuables, ce qu'une suppression rendrait
 *       impossible à reconstituer.</li>
 * </ul>
 */
public final class AppairageAppareil {

    private final String numeroDeSerie;
    private final String codeModele;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String appairePar;
    private final Instant appairéA;

    private Instant termineA;
    private String motifDeFin;

    private AppairageAppareil(String numeroDeSerie, String codeModele, IdentifiantUsager usager,
                              IdentifiantEtablissement etablissement, String appairePar,
                              Instant appairéA) {
        this.numeroDeSerie = numeroDeSerie;
        this.codeModele = codeModele;
        this.usager = usager;
        this.etablissement = etablissement;
        this.appairePar = appairePar;
        this.appairéA = appairéA;
    }

    public static AppairageAppareil appairer(String numeroDeSerie, ModeleAppareil modele,
                                             IdentifiantUsager usager,
                                             IdentifiantEtablissement etablissement,
                                             String auteur, Instant maintenant) {
        if (numeroDeSerie == null || numeroDeSerie.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.numero-serie-appareil-obligatoire",
                    "Le numéro de série de l'appareil est obligatoire.");
        }
        if (modele == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.modele-appareil-obligatoire",
                    "Le modèle de l'appareil est obligatoire.");
        }
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.appairage-porte-toujours-usager-etablissement",
                    "Un appairage porte toujours son usager et son établissement.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.appairage-toujours-imputable-qui-fait",
                    "Un appairage est toujours imputable à qui l'a fait.");
        }
        return new AppairageAppareil(numeroDeSerie.trim().toUpperCase(), modele.code(), usager,
                etablissement, auteur, maintenant);
    }

    /** Reconstitution depuis la persistance. */
    public static AppairageAppareil reconstituer(String numeroDeSerie, String codeModele,
                                                 IdentifiantUsager usager,
                                                 IdentifiantEtablissement etablissement,
                                                 String appairePar, Instant appairéA,
                                                 Instant termineA, String motifDeFin) {
        AppairageAppareil appairage = new AppairageAppareil(numeroDeSerie, codeModele, usager,
                etablissement, appairePar, appairéA);
        appairage.termineA = termineA;
        appairage.motifDeFin = motifDeFin;
        return appairage;
    }

    public void terminer(String motif, Instant maintenant) {
        if (termineA != null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.appairage-deja-termine",
                    "Cet appairage est déjà terminé.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.clore-appairage-exige-motif-recuperation-panne-perte",
                    "Clore un appairage exige un motif : récupération, panne, perte ou fin de suivi "
                            + "n'appellent pas la même suite.");
        }
        termineA = maintenant;
        motifDeFin = motif.trim();
    }

    public boolean estActifA(Instant instant) {
        return !appairéA.isAfter(instant) && (termineA == null || termineA.isAfter(instant));
    }

    public String numeroDeSerie() {
        return numeroDeSerie;
    }

    public String codeModele() {
        return codeModele;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String appairePar() {
        return appairePar;
    }

    public Instant appairéA() {
        return appairéA;
    }

    public Optional<Instant> termineA() {
        return Optional.ofNullable(termineA);
    }

    public Optional<String> motifDeFin() {
        return Optional.ofNullable(motifDeFin);
    }
}
