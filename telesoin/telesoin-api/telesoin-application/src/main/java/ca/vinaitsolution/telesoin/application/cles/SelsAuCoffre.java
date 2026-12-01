package ca.vinaitsolution.telesoin.application.cles;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Le sel de pseudonymisation au coffre de clés (Devis 16.10, 18.11; ADR-0060, ADR-0101) : un sel par
 * établissement, tiré au hasard, <strong>enveloppé par sa clé maîtresse</strong> au service de clés et conservé
 * enveloppé; il n'est jamais écrit en clair, ni en base, ni en configuration.
 *
 * <p>Le cycle de vie est celui d'une clé de données : génération au premier besoin, renouvellement par
 * l'exploitation, effacement cryptographique avec la clé maîtresse à la fin du contrat. Chaque étape est consignée au
 * registre des clés, en ajout seul. Un renouvellement ajoute une version : les pseudonymes déjà remis, calculés sous
 * l'ancienne, ne changent pas, et chaque extraction dit sous quelle version elle est calculée.
 */
public class SelsAuCoffre implements SelsDePseudonymisation {

    private static final int OCTETS_DU_SEL = 32;

    private final ServiceDeCles service;
    private final DepotSelsEnveloppes depot;
    private final GererLesCles cles;
    private final SecureRandom aleatoire;
    private final Clock horloge;

    /** Le service de clés et le registre (par {@code cles}), le dépôt des sels, l'aléa et l'horloge. */
    public record Dependances(ServiceDeCles service, DepotSelsEnveloppes depot, GererLesCles cles,
                              SecureRandom aleatoire) {
    }

    public SelsAuCoffre(Dependances dependances, Clock horloge) {
        this.service = dependances.service();
        this.depot = dependances.depot();
        this.cles = dependances.cles();
        this.aleatoire = dependances.aleatoire();
        this.horloge = horloge;
    }

    @Override
    public SelDePseudonymisation courant(IdentifiantEtablissement etablissement) {
        List<SelEnveloppe> versions = depot.versions(etablissement);
        if (versions.isEmpty()) {
            creer(etablissement, 1, NatureDEvenementDeCle.SEL_GENERE, "systeme",
                    "Première extraction pseudonymisée");
            versions = depot.versions(etablissement);
        }
        SelEnveloppe derniere = versions.getLast();
        return lire(etablissement, derniere);
    }

    /**
     * Renouvelle le sel de l'établissement : une version nouvelle s'applique aux extractions suivantes; les
     * précédentes restent au registre. Réservé à l'exploitation de la plateforme, motif obligatoire.
     */
    @Journalise(ActeJournalise.RENOUVELER_LE_SEL_DE_PSEUDONYMISATION)
    public GererLesCles.VueEvenement renouveler(ContexteAutorisation contexte, IdentifiantEtablissement etablissement,
                                               String motif) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.application.cles.renouvellement-sel-dit-pourquoi-motif-obligatoire",
                    "Un renouvellement du sel dit pourquoi : le motif est obligatoire.");
        }
        List<SelEnveloppe> versions = depot.versions(etablissement);
        if (versions.isEmpty()) {
            throw new RegleMetierViolee("refus.application.cles.aucun-sel-encore-ete-genere-etablissement-rien",
                    "Aucun sel n'a encore été généré pour cet établissement : rien à renouveler.");
        }
        return creer(etablissement, versions.getLast().version() + 1, NatureDEvenementDeCle.SEL_RENOUVELE,
                contexte.identifiantUtilisateur(), motif.strip())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.cles.sel-vient-etre-renouvele-ailleurs-relisez-registre",
                        "Le sel vient d'être renouvelé par ailleurs : relisez le "
                        + "registre avant de recommencer."));
    }

    /** La version créée, consignée au registre; vide si une création concurrente l'a précédée. */
    private Optional<GererLesCles.VueEvenement> creer(IdentifiantEtablissement etablissement, int version,
                                           NatureDEvenementDeCle nature, String par, String motif) {
        if (cles.estDetruite(etablissement)) {
            throw new CleDetruite("La clé de cet établissement a été détruite : aucun sel ne s'y crée.");
        }
        byte[] sel = new byte[OCTETS_DU_SEL];
        aleatoire.nextBytes(sel);
        try {
            boolean premiere = !cles.estGeneree(etablissement);
            CleEnveloppee enveloppee = service.envelopper(etablissement, sel);
            if (premiere) {
                cles.generee(etablissement, enveloppee.versionDeCle());
            }
            if (!depot.ajouterSiAbsente(new SelEnveloppe(etablissement, version, enveloppee, par, horloge.instant()))) {
                // Une extraction concurrente l'a créée la première : c'est la sienne qui fait foi.
                return Optional.empty();
            }
            return Optional.of(cles.selConsigne(etablissement, nature, "sel-v" + version, par, motif));
        } finally {
            Arrays.fill(sel, (byte) 0);
        }
    }

    private SelDePseudonymisation lire(IdentifiantEtablissement etablissement, SelEnveloppe enveloppe) {
        byte[] sel = service.desenvelopper(etablissement, enveloppe.sel());
        try {
            return new SelDePseudonymisation(enveloppe.version(), HexFormat.of().formatHex(sel));
        } finally {
            Arrays.fill(sel, (byte) 0);
        }
    }
}
