package ca.vinaitsolution.telesoin.application.cles;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.cles.EffacementCryptographique;
import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Cycle de vie de la clé maîtresse d'un établissement (Devis 16.10, 22.4; ADR-0060) : la génération se fait au
 * premier chiffrement ({@link ChiffrerAuRepos}); l'exploitation consulte le registre et fait pivoter la clé; la
 * destruction de fin de contrat la détruit — l'effacement cryptographique. Chaque étape est consignée au registre,
 * qui ne contient jamais de clé.
 */
public class GererLesCles implements EffacementCryptographique {

    private final ServiceDeCles service;
    private final RegistreDesCles registre;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public GererLesCles(ServiceDeCles service, RegistreDesCles registre, Clock horloge, Supplier<UUID> identifiants) {
        this.service = service;
        this.registre = registre;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Une étape du cycle de vie, telle que l'écran d'exploitation la montre. */
    public record VueEvenement(String nature, String libelle, String versionDeCle, String par, String le,
                               String motif) {
    }

    /** L'historique de la clé de l'établissement; réservé à l'exploitation de la plateforme. */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_CLES)
    public List<VueEvenement> registre(ContexteAutorisation contexte, IdentifiantEtablissement etablissement) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return registre.historique(etablissement).stream().map(GererLesCles::vue).toList();
    }

    /** Fait pivoter la clé maîtresse : la nouvelle version enveloppe désormais; les anciennes désenveloppent encore. */
    @Journalise(ActeJournalise.PIVOTER_UNE_CLE)
    public VueEvenement pivoter(ContexteAutorisation contexte, IdentifiantEtablissement etablissement, String motif) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        if (!estGeneree(etablissement)) {
            throw new RegleMetierViolee("refus.application.cles.aucune-cle-encore-ete-generee-etablissement-rien",
                    "Aucune clé n'a encore été générée pour cet établissement : rien à pivoter.");
        }
        if (estDetruite(etablissement)) {
            throw new RegleMetierViolee("refus.application.cles.cle-etablissement-ete-detruite-pivote-plus",
                    "La clé de cet établissement a été détruite : elle ne pivote plus.");
        }
        String version = service.pivoter(etablissement);
        EvenementDeCle evenement = consigner(etablissement, NatureDEvenementDeCle.PIVOTEE, version,
                contexte.identifiantUtilisateur(), motif);
        return vue(evenement);
    }

    /**
     * Effacement cryptographique à la fin du contrat : détruit la clé, si l'établissement en a une et qu'elle ne
     * l'est pas déjà.
     */
    @Override
    public void effacer(IdentifiantEtablissement etablissement, String executant) {
        if (registre.historique(etablissement).isEmpty() || estDetruite(etablissement)) {
            return;
        }
        service.detruire(etablissement);
        consigner(etablissement, NatureDEvenementDeCle.DETRUITE, null, executant,
                "Destruction de fin de contrat : effacement cryptographique");
    }

    /** Consigne la génération de la clé, au premier chiffrement (appelé par {@link ChiffrerAuRepos}). */
    void generee(IdentifiantEtablissement etablissement, String version) {
        consigner(etablissement, NatureDEvenementDeCle.GENEREE, version, "systeme", "Premier chiffrement");
    }

    /** Consigne une étape du sel de pseudonymisation (appelé par {@link SelsAuCoffre}, ADR-0101). */
    VueEvenement selConsigne(IdentifiantEtablissement etablissement, NatureDEvenementDeCle nature, String version,
                             String par, String motif) {
        return vue(consigner(etablissement, nature, version, par, motif));
    }

    boolean estGeneree(IdentifiantEtablissement etablissement) {
        return !registre.historique(etablissement).isEmpty();
    }

    boolean estDetruite(IdentifiantEtablissement etablissement) {
        return registre.historique(etablissement).stream()
                .anyMatch(evenement -> evenement.nature() == NatureDEvenementDeCle.DETRUITE);
    }

    private EvenementDeCle consigner(IdentifiantEtablissement etablissement, NatureDEvenementDeCle nature,
                                     String version, String par, String motif) {
        EvenementDeCle evenement = new EvenementDeCle(identifiants.get(), etablissement, nature, version, par,
                horloge.instant(), motif);
        registre.consigner(evenement);
        return evenement;
    }

    private static VueEvenement vue(EvenementDeCle evenement) {
        return new VueEvenement(evenement.nature().name(), evenement.nature().libelle(), evenement.versionDeCle(),
                evenement.par(), evenement.le().toString(), evenement.motif());
    }
}
