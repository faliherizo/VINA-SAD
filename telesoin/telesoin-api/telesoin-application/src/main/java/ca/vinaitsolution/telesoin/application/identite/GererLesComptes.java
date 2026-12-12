package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CompteDUsagerParInvitation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantIndisponible;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Administration des comptes d'un établissement.
 *
 * <p>Deux règles gouvernent tout :
 *
 * <ul>
 *   <li><strong>on n'administre que son propre établissement.</strong> L'établissement du compte
 *       créé est celui de l'administrateur, jamais un paramètre : accepter un établissement en
 *       entrée rouvrirait exactement la porte que l'authentification vient de fermer ;</li>
 *   <li><strong>chacun change son propre mot de passe</strong> sans être administrateur, et
 *       personne ne change celui d'un autre — un administrateur ne peut que réinitialiser, ce qui
 *       lève le drapeau « à changer » et laisse une trace.</li>
 * </ul>
 */
public class GererLesComptes {

    /**
     * Longueur minimale.
     *
     * <p>Douze plutôt que huit, et aucune exigence de caractères spéciaux : c'est la
     * recommandation du NIST depuis 2017, et les règles de composition produisent surtout des
     * mots de passe notés sur un papier collé à l'écran.
     */

    private final DepotComptes depot;
    private final EmpreinteMotDePasse empreintes;
    private final PolitiqueDesMotsDePasse politique;
    private final PlafondDesLicences plafond;
    private final CumulDesRolesDeDepart separation;
    private final Clock horloge;

    public GererLesComptes(DepotComptes depot, EmpreinteMotDePasse empreintes, ReglesDesComptes regles,
                           Clock horloge) {
        this.depot = depot;
        this.empreintes = empreintes;
        this.politique = regles.motsDePasse();
        this.plafond = regles.licences();
        this.separation = regles.separation();
        this.horloge = horloge;
    }

    public record VueCompte(String identifiant, String nomAffichage, String etablissement,
                            List<String> roles, boolean actif, boolean verrouille,
                            boolean motDePasseAChanger, Instant creeA, Instant derniereConnexion) {
    }

    public record Creation(String identifiant, String nomAffichage, Set<String> roles,
                           String motDePasseInitial) {
    }

    public List<VueCompte> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
        Instant maintenant = horloge.instant();
        return depot.deLEtablissement(contexte, contexte.etablissement()).stream()
                .map(compte -> versVue(compte, maintenant))
                .toList();
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_COMPTE)
    public VueCompte creer(ContexteAutorisation contexte, Creation creation) {
        contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
        politique.exigerAcceptable(contexte.etablissement(), creation.motDePasseInitial());

        exigerIdentifiantDisponible(creation.identifiant());

        Set<Role> roles = rolesAccordables(contexte, creation.roles());
        plafond.exigerUnePlaceLibre(contexte.etablissement(), roles);
        separation.exigerCompatible(contexte.etablissement(), creation.identifiant(), roles);

        CompteUtilisateur compte = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                creation.identifiant(),
                // Un compte créé à l'écran est celui d'une personne dont le compte est l'identité
                // (personnel, proche aidant, partenaire) : ses deux identités se confondent. Le
                // compte d'un usager, reconnu par l'UUID de sa fiche, ne s'ouvre pas ici mais à
                // l'activation de son invitation (ADR-0244) : rolesAccordables le refuse.
                creation.identifiant(),
                // L'établissement vient du contexte, jamais de la demande.
                contexte.etablissement(),
                creation.nomAffichage(),
                roles,
                empreintes.calculer(creation.motDePasseInitial()),
                true), horloge.instant());

        depot.enregistrer(compte);
        return versVue(compte, horloge.instant());
    }

    /** Chacun change le sien : l'ancien mot de passe est exigé, l'administration n'y sert à rien. */
    @Journalise(ActeJournalise.CHANGER_SON_MOT_DE_PASSE)
    public void changerSonMotDePasse(ContexteAutorisation contexte, String ancien,
                                     String nouveau) {
        CompteUtilisateur compte = charger(contexte.identifiantUtilisateur());

        if (!empreintes.correspond(ancien, compte.empreinteMotDePasse())) {
            throw new AccesRefuse("refus.application.identite.ancien-mot-passe-correspond",
                    "L'ancien mot de passe ne correspond pas.");
        }
        politique.exigerAcceptable(contexte.etablissement(), nouveau);
        if (empreintes.correspond(nouveau, compte.empreinteMotDePasse())) {
            throw new RegleMetierViolee(
                    "refus.application.identite.nouveau-mot-passe-identique-ancien-changer", "Le nouveau mot de passe est identique à l'ancien : le changer n'aurait aucun "
                            + "effet.");
        }

        compte.changerLeMotDePasse(empreintes.calculer(nouveau), horloge.instant());
        depot.enregistrer(compte);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_COMPTE)
    public void reinitialiserLeMotDePasse(ContexteAutorisation contexte, String identifiant,
                                          String motDePasseProvisoire) {
        contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
        politique.exigerAcceptable(contexte.etablissement(), motDePasseProvisoire);

        CompteUtilisateur compte = chargerDeLEtablissement(contexte, identifiant);

        compte.changerLeMotDePasse(empreintes.calculer(motDePasseProvisoire), horloge.instant());
        // Provisoire, donc à changer : il est connu de deux personnes tant qu'il n'a pas servi.
        depot.enregistrer(marquerAChanger(compte));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_COMPTE)
    public void desactiver(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
        CompteUtilisateur compte = chargerDeLEtablissement(contexte, identifiant);

        if (compte.identifiant().equals(contexte.identifiantUtilisateur())) {
            throw new RegleMetierViolee(
                    "refus.application.identite.vous-pouvez-desactiver-votre-propre-compte", "Vous ne pouvez pas désactiver votre propre compte : l'établissement se "
                            + "retrouverait sans administrateur.");
        }
        compte.desactiver();
        depot.enregistrer(compte);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_COMPTE)
    public void reactiver(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
        CompteUtilisateur compte = chargerDeLEtablissement(contexte, identifiant);
        // Réactiver un compte reprend une licence : le plafond s'applique comme à la création.
        plafond.exigerUnePlaceLibre(contexte.etablissement(), compte.roles());
        compte.reactiver();
        depot.enregistrer(compte);
    }

    /**
     * US-648 (E10) — l'identifiant est unique sur toute la plateforme : pris ici ou dans un autre établissement, le refus
     * est le même, neutre, sans écho de la valeur. Une seule lecture, la même pour tous les cas, garde aussi le délai
     * de réponse indistinct. L'identifiant est lu comme le compte l'enregistrera — sans espaces, en minuscules —,
     * pour que la casse ne fasse passer un doublon devant aucun dépôt.
     */
    private void exigerIdentifiantDisponible(String identifiant) {
        if (depot.identifiantDeConnexionPris(identifiant == null ? "" : identifiant.trim().toLowerCase())) {
            throw new IdentifiantIndisponible();
        }
    }

    private CompteUtilisateur charger(String identifiant) {
        return depot.parIdentifiantDeConnexion(identifiant == null ? "" : identifiant.toLowerCase())
                .orElseThrow(GererLesComptes::compteIntrouvable);
    }

    /**
     * Un administrateur n'agit que sur les comptes de son établissement.
     *
     * <p>Le port de lecture par identifiant ignore le cloisonnement — il le doit, l'authentification
     * précède le contexte —, et c'est donc ici que la règle se pose. Sans elle, l'administrateur
     * d'un établissement réinitialiserait le mot de passe d'un compte d'un autre.
     *
     * <p>US-648 — un compte d'un autre établissement est « introuvable », exactement comme un compte qui n'existe
     * pas : un refus d'accès distinct (403 contre 404) dirait à l'administration qu'il existe ailleurs.
     */
    private CompteUtilisateur chargerDeLEtablissement(ContexteAutorisation contexte, String identifiant) {
        return depot.parIdentifiantDeConnexion(identifiant == null ? "" : identifiant.toLowerCase())
                .filter(compte -> compte.etablissement().equals(contexte.etablissement()))
                .orElseThrow(GererLesComptes::compteIntrouvable);
    }

    private static RessourceIntrouvable compteIntrouvable() {
        return new RessourceIntrouvable("refus.application.identite.compte-introuvable", "Compte introuvable.");
    }

    private static CompteUtilisateur marquerAChanger(CompteUtilisateur compte) {
        return CompteUtilisateur.reconstituer(compte.identifiant(), compte.identifiantMetier(),
                compte.etablissement(), compte.nomAffichage(), compte.roles(), compte.creeA(),
                new CompteUtilisateur.EtatPersiste(compte.empreinteMotDePasse(), compte.estActif(),
                        0, null, compte.derniereConnexion().orElse(null), true));
    }

    /**
     * Ce qu'une administration a le droit d'accorder.
     *
     * <p>Elle crée les comptes de son établissement — soignants compris : c'est son métier, et le
     * lui interdire obligerait à faire créer les infirmières par une infirmière. Ce qu'elle ne peut
     * pas accorder, c'est le rôle d'exploitant de la plateforme.
     *
     * <p>Sans cette borne, une administration ouvrirait un compte porteur de
     * {@code ROLE_TS_SUPER_ADMIN}, s'y connecterait, et disposerait du registre de <em>tous</em> les
     * établissements. Le cloisonnement ne tiendrait plus à une règle mais à la discrétion de chaque
     * administrateur local — c'est-à-dire à rien.
     *
     * <p>Elle n'accorde pas non plus le rôle d'usager (US-641, ADR-0244) : ce compte-là n'a de sens que rattaché à la
     * fiche, que cet écran ne connaît pas. Il s'ouvrirait, se connecterait, et n'atteindrait aucun dossier.
     */
    private static Set<Role> rolesAccordables(ContexteAutorisation contexte, Set<String> codes) {
        Set<Role> demandes = rolesDepuis(codes);
        if (demandes.contains(Role.ROLE_TS_SUPER_ADMIN)
                && !contexte.possede(Role.ROLE_TS_SUPER_ADMIN)) {
            throw new AccesRefuse(
                    "refus.application.identite.administration-etablissement-accorde-role", "L'administration d'un établissement n'accorde pas le rôle d'exploitant de la "
                            + "plateforme : il traverse les établissements, elle non.");
        }
        if (demandes.stream().anyMatch(Role::sObtientParInvitation)) {
            throw new CompteDUsagerParInvitation();
        }
        return demandes;
    }

    private static Set<Role> rolesDepuis(Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            throw new RegleMetierViolee("refus.application.identite.compte-porte-moins-role",
                    "Un compte porte au moins un rôle.");
        }
        Set<Role> roles = EnumSet.noneOf(Role.class);
        for (String code : codes) {
            try {
                roles.add(Role.valueOf(code.trim().toUpperCase()));
            } catch (IllegalArgumentException inconnu) {
                throw new RegleMetierViolee("refus.application.identite.role-inconnu",
                        "Rôle inconnu : « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code)));
            }
        }
        return roles;
    }

    private static VueCompte versVue(CompteUtilisateur compte, Instant maintenant) {
        return new VueCompte(compte.identifiant(), compte.nomAffichage(),
                compte.etablissement().code(),
                compte.roles().stream().map(Role::name).sorted().toList(),
                compte.estActif(), compte.estVerrouilleA(maintenant), compte.motDePasseAChanger(),
                compte.creeA(), compte.derniereConnexion().orElse(null));
    }
}
