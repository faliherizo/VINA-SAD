package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.securite.Constat;
import ca.vinaitsolution.telesoin.domain.securite.DepotDetections;
import ca.vinaitsolution.telesoin.domain.securite.DetecteurDEvenements;
import ca.vinaitsolution.telesoin.domain.securite.Detection;
import ca.vinaitsolution.telesoin.domain.securite.SeuilsDeDetection;
import ca.vinaitsolution.telesoin.domain.securite.SourceDesSignaux;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * FONC-S08 (Contrat 10.23.05 a) — relit les traces de chaque établissement actif et propose les
 * événements que franchissent les seuils déclarés.
 *
 * <p>Déclenché par l'ordonnanceur, toutes les cinq minutes : le verrou d'un compte dure quinze minutes
 * et s'efface à la connexion suivante; repasser moins souvent laisserait filer des verrouillages. Aussi
 * déclenchable par l'exploitation, qui peut vouloir constater sans attendre — c'est le même calcul.
 *
 * <p>Il propose, il n'ouvre pas : une détection attend qu'une personne la qualifie (voir
 * {@link QualifierLesDetections}).
 */
public class DetecterLesEvenementsDeSecurite {

    static final String MODULE = "plateforme";

    private final DepotEtablissements etablissements;
    private final DepotDetections detections;
    private final SourceDesSignaux source;
    private final ParametresDEtablissement parametres;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public DetecterLesEvenementsDeSecurite(DepotEtablissements etablissements, DepotDetections detections,
                                           SourceDesSignaux source, ParametresDEtablissement parametres,
                                           Clock horloge, Supplier<UUID> identifiants) {
        this.etablissements = etablissements;
        this.detections = detections;
        this.source = source;
        this.parametres = parametres;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Résultat d'un passage lancé par l'exploitation. */
    public record Passage(int proposees, List<VueDetection> aQualifier) {
    }

    /** Passage de l'ordonnanceur : sans contexte, il ne lit que des traces et n'ouvre rien. */
    public int executer() {
        Instant maintenant = horloge.instant();
        int proposees = 0;
        for (Etablissement etablissement : etablissements.tous()) {
            if (etablissement.actif()) {
                proposees += detecterPour(etablissement.identifiant(), maintenant);
            }
        }
        return proposees;
    }

    @Journalise(ActeJournalise.QUALIFIER_UNE_DETECTION_DE_SECURITE)
    public Passage lancer(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        int proposees = executer();
        return new Passage(proposees, detections.aQualifier().stream().map(VueDetection::de).toList());
    }

    private int detecterPour(IdentifiantEtablissement etablissement, Instant maintenant) {
        SeuilsDeDetection seuils = seuils(etablissement);
        Instant debut = maintenant.minus(seuils.fenetre());
        List<Constat> constats = new DetecteurDEvenements(seuils).constater(
                source.occurrences(etablissement, debut, maintenant),
                detections.releveesDepuis(etablissement, debut), maintenant);
        constats.forEach(constat -> detections.proposer(Detection.proposer(identifiants.get(), etablissement, constat)));
        return constats.size();
    }

    /* DYN-05 : les seuils sont des paramètres du socle, réglables par établissement, datés. */
    private SeuilsDeDetection seuils(IdentifiantEtablissement etablissement) {
        ConfigurationDeModule enVigueur = parametres.enVigueur(etablissement, MODULE);
        return new SeuilsDeDetection(Duration.ofMinutes(enVigueur.entier("securiteFenetreDeDetectionMinutes")),
                (int) enVigueur.entier("securiteSeuilRefusRepetes"),
                (int) enVigueur.entier("securiteSeuilVerrouillages"),
                (int) enVigueur.entier("securiteSeuilTramesInconnues"));
    }
}
