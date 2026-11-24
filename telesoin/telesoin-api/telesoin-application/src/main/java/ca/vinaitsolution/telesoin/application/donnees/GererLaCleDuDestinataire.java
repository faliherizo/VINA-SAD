package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.LecteurDeClePublique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Optional;

/**
 * Devis 20.2, 22.1 (ADR-0083) — l'administration de l'établissement enregistre la clé publique OpenPGP du
 * destinataire que l'organisme désigne; chaque archive exportée ensuite est chiffrée pour elle.
 *
 * <p>La même permission que l'export : qui peut emporter les données décide pour qui elles sont chiffrées. La clé
 * se remplace, elle ne se retire pas : revenir à une archive en clair n'est pas un geste d'écran, c'est une
 * décision de l'organisme (ADR-0083, options écartées).
 */
public class GererLaCleDuDestinataire {

    private static final String PERMISSION = "plateforme.donnees.exporter";

    private final LecteurDeClePublique lecteur;
    private final DepotClesDuDestinataire cles;
    private final Horodatage horodatage;

    public GererLaCleDuDestinataire(LecteurDeClePublique lecteur, DepotClesDuDestinataire cles,
                                    Horodatage horodatage) {
        this.lecteur = lecteur;
        this.cles = cles;
        this.horodatage = horodatage;
    }

    public Optional<VueCleDuDestinataire> consulter(ContexteAutorisation contexte) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        return cles.enVigueur(contexte.etablissement()).map(VueCleDuDestinataire::de);
    }

    /** Lit, éprouve et enregistre la clé; la précédente reste au registre. */
    @Journalise(ActeJournalise.ENREGISTRER_LA_CLE_DU_DESTINATAIRE)
    public VueCleDuDestinataire enregistrer(ContexteAutorisation contexte, String armure) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        CleDuDestinataire cle = lecteur.lire(armure);
        CleEnregistree enregistree = new CleEnregistree(contexte.etablissement(), cle,
                contexte.identifiantUtilisateur(), horodatage.maintenant());
        cles.enregistrer(enregistree);
        return VueCleDuDestinataire.de(enregistree);
    }
}
