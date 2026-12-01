package ca.vinaitsolution.telesoin.application.objetconnecte;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.objetconnecte.AppairageAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Connexion d'un objet connecté au dossier d'un usager (section 9 de l'avis).
 *
 * <p>Appairer, c'est décider où iront les mesures d'un appareil. Deux vérifications le précèdent, et
 * chacune ferme une voie d'incident réelle :
 *
 * <ul>
 *   <li>l'usager doit avoir un <strong>suivi ouvert</strong>. Un appareil apparié à quelqu'un qui
 *       n'est pas suivi émettra des mesures que personne ne regardera ;</li>
 *   <li>l'appareil ne doit pas avoir d'<strong>appairage actif ailleurs</strong>. Sans cela, une
 *       réattribution mal close range les mesures du nouvel usager au dossier du précédent — un
 *       incident de confidentialité qui ne se découvre qu'en relisant les dossiers.</li>
 * </ul>
 *
 * <p>S'y ajoute le consentement de l'usager à la finalité qui encadre les objets connectés (critère
 * 16.18 du Devis, ADR-0028) : un refus ou une révocation consignés — ou, si l'établissement l'exige,
 * l'absence d'accord — refusent l'appairage, motif en clair.
 */
public class ConnecterUnAppareil {

    private final DepotObjetsConnectes depot;
    private final DepotEpisodesSuivi depotEpisodes;
    private final ConsentementsParFinalite consentements;
    private final Clock horloge;

    public ConnecterUnAppareil(DepotObjetsConnectes depot, DepotEpisodesSuivi depotEpisodes,
                               ConsentementsParFinalite consentements, Clock horloge) {
        this.depot = depot;
        this.depotEpisodes = depotEpisodes;
        this.consentements = consentements;
        this.horloge = horloge;
    }

    public record VueAppairage(String numeroDeSerie, String codeModele, String fabricant,
                               String modele, String famille, String protocole, String format,
                               String usager, String appairePar, Instant appaireA,
                               Instant termineA, String motifDeFin, boolean actif) {
    }

    @Journalise(ActeJournalise.APPAIRER_APPAREIL)
    public void appairer(ContexteAutorisation contexte, String numeroDeSerie, String codeModele,
                         IdentifiantUsager usager) {
        contexte.exigerPermission("objets-connectes.appareils.appairer",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);

        ModeleAppareil modele = CatalogueDesModeles.parCode(codeModele)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.objetconnecte.modele-inconnu-consultez-catalogue-modeles-pris-charge",
                        "Modèle inconnu : « {{codeModele}} ». Consultez le catalogue des modèles pris en charge.",
                        ParametreDeRefus.texte("codeModele", String.valueOf(codeModele))));

        depotEpisodes.episodeOuvertDe(contexte, usager).orElseThrow(() -> new RegleMetierViolee("refus.application.objetconnecte.usager-aucun-suivi-ouvert-appareil-emettrait-mesures",
                "Cet usager n'a aucun suivi ouvert : l'appareil émettrait des mesures que personne "
                        + "ne regarderait."));

        consentements.exiger(contexte.etablissement(), usager, TraitementSoumisAuConsentement.OBJETS_CONNECTES);

        if (depot.appareilApparie(numeroDeSerie)) {
            exigerLeMemeAppairage(contexte, numeroDeSerie, codeModele, usager);
            return;
        }

        depot.enregistrerAppairage(AppairageAppareil.appairer(numeroDeSerie, modele, usager,
                contexte.etablissement(), contexte.identifiantUtilisateur(), horloge.instant()));
    }

    /**
     * L'appareil est déjà apparié : redemander le même appairage — même usager, même modèle — ne change
     * rien et réussit (un banc ou un écran qui se relance ne doit pas lire un refus qu'il confondrait avec
     * le cas grave). Tout autre appairage se refuse, en disant lequel des deux cas c'est.
     *
     * <p>L'appairage actif n'est lu que dans l'établissement de la session : un appareil apparié ailleurs
     * reste « apparié à un autre usager », sans rien révéler de cet appairage (ADR-0090).
     */
    private void exigerLeMemeAppairage(ContexteAutorisation contexte, String numeroDeSerie, String codeModele,
                                       IdentifiantUsager usager) {
        Optional<AppairageAppareil> actif = depot.appairageActif(contexte, numeroDeSerie)
                .filter(appairage -> appairage.usager().equals(usager));
        if (actif.isEmpty()) {
            throw new RegleMetierViolee("refus.application.objetconnecte.appareil-apparie-autre-usager",
                    "L'appareil « {{numero}} » est déjà apparié à un autre usager. Clôturez l'appairage "
                            + "précédent avant de le réattribuer — sans quoi ses mesures iraient au "
                            + "dossier de l'usager précédent.", ParametreDeRefus.texte("numero", numeroDeSerie));
        }
        if (!actif.get().codeModele().equals(codeModele)) {
            throw new RegleMetierViolee("refus.application.objetconnecte.appareil-apparie-cet-usager-autre-modele",
                    "L'appareil « {{numero}} » est déjà apparié à cet usager sous le modèle « {{modele}} ». "
                            + "Clôturez cet appairage avant d'en déclarer un autre modèle.",
                    ParametreDeRefus.texte("numero", numeroDeSerie),
                    ParametreDeRefus.texte("modele", actif.get().codeModele()));
        }
    }

    @Journalise(ActeJournalise.APPAIRER_APPAREIL)
    public void clore(ContexteAutorisation contexte, String numeroDeSerie, String motif) {
        contexte.exigerPermission("objets-connectes.appareils.appairer",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);

        AppairageAppareil appairage = depot.appairageActif(contexte, numeroDeSerie)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.objetconnecte.aucun-appairage-actif-appareil",
                        "Aucun appairage actif pour l'appareil « {{numeroDeSerie}} ».",
                        ParametreDeRefus.texte("numeroDeSerie", String.valueOf(numeroDeSerie))));

        contexte.exigerMemeEtablissement(appairage.etablissement());
        appairage.terminer(motif, horloge.instant());
        depot.enregistrerAppairage(appairage);
    }

    public List<VueAppairage> appairagesDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("objets-connectes.appareils.consulter",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
        Instant maintenant = horloge.instant();
        return depot.appairagesDe(contexte, usager).stream()
                .map(appairage -> versVue(appairage, maintenant)).toList();
    }

    /**
     * Trames archivées, pour le diagnostic de l'intégration. La consultation des appareils décide
     * ici (DYN-09) : l'adresse lisait le dépôt sans rien vérifier, la porte du transport filtrant
     * seule par rôle codé.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_TRAMES)
    public Page<DepotObjetsConnectes.TrameArchivee> trames(ContexteAutorisation contexte, String numeroDeSerie,
                                                           Pagination pagination) {
        contexte.exigerPermission("objets-connectes.appareils.consulter",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
        return depot.trames(contexte, numeroDeSerie, pagination);
    }

    public Page<VueAppairage> lister(ContexteAutorisation contexte, Pagination pagination) {
        // L'inscription y figure parce qu'elle apparie : refuser la liste à qui peut apparier
        // produit un écran dont la seule action possible est aveugle — et c'est ce qui se
        // produisait, l'agent d'inscription ouvrant la page pour n'y lire qu'un refus.
        contexte.exigerPermission("objets-connectes.appareils.consulter",
                Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
        Instant maintenant = horloge.instant();
        return depot.appairages(contexte, pagination)
                .transformer(appairage -> versVue(appairage, maintenant));
    }

    private static VueAppairage versVue(AppairageAppareil appairage, Instant maintenant) {
        ModeleAppareil modele = CatalogueDesModeles.parCode(appairage.codeModele()).orElse(null);
        return new VueAppairage(
                appairage.numeroDeSerie(),
                appairage.codeModele(),
                modele == null ? null : modele.fabricant(),
                modele == null ? null : modele.modele(),
                modele == null ? null : modele.famille().libelle(),
                modele == null ? null : modele.protocole().libelle(),
                modele == null ? null : modele.format().libelle(),
                appairage.usager().toString(),
                appairage.appairePar(),
                appairage.appairéA(),
                appairage.termineA().orElse(null),
                appairage.motifDeFin().orElse(null),
                appairage.estActifA(maintenant));
    }
}
