package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeEntente;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeFiche;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueDetailDuPartenaire;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePartenaire;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Le répertoire des partenaires et prestataires (critères 8.1 et 8.3 du Devis, ADR-0047) : fiche en versions
 * (coordonnées, type, territoires desservis, services offerts, capacité, responsables, statut), ententes de
 * base, et comptes rattachés pour le portail.
 *
 * <p>Le lisent l'intervenant (pour orienter), le pilotage et l'administration; le tiennent le pilotage et
 * l'administration; seule l'administration, qui tient les comptes, rattache un compte à un partenaire.
 */
public class GererLeRepertoireDesPartenaires {

    private final AccesAuxPartenaires acces;

    public GererLeRepertoireDesPartenaires(SourcesDesPartenaires sources) {
        this.acces = new AccesAuxPartenaires(sources);
    }

    @Journalise(ActeJournalise.CONSULTER_LE_REPERTOIRE_DES_PARTENAIRES)
    public List<VuePartenaire> lister(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLaConsultationDuRepertoire(contexte);
        RedactionDesPartenaires redaction = new RedactionDesPartenaires(acces, contexte);
        return acces.sources().partenaires().partenaires(contexte).stream()
                .sorted(Comparator.comparing(partenaire -> partenaire.fiche().nom()))
                .map(partenaire -> vue(contexte, redaction, partenaire)).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LE_REPERTOIRE_DES_PARTENAIRES)
    public VueDetailDuPartenaire consulter(ContexteAutorisation contexte, String partenaire) {
        AccesAuxPartenaires.exigerLaConsultationDuRepertoire(contexte);
        return detail(contexte, acces.partenaire(contexte, partenaire));
    }

    @Journalise(ActeJournalise.INSCRIRE_UN_PARTENAIRE)
    public VueDetailDuPartenaire inscrire(ContexteAutorisation contexte, CommandeFiche commande) {
        AccesAuxPartenaires.exigerLaGestionDuRepertoire(contexte);
        Partenaire partenaire = Partenaire.inscrire(acces.nouvelIdentifiant(), contexte.etablissement(),
                fiche(contexte, commande), contexte.identifiantUtilisateur(), acces.maintenant(contexte));
        acces.sources().partenaires().inscrire(partenaire);
        return detail(contexte, partenaire);
    }

    /** Une nouvelle version de la fiche : modifier, suspendre ou réactiver le partenaire. */
    @Journalise(ActeJournalise.MODIFIER_UN_PARTENAIRE)
    public VueDetailDuPartenaire modifier(ContexteAutorisation contexte, String partenaire, CommandeFiche commande) {
        AccesAuxPartenaires.exigerLaGestionDuRepertoire(contexte);
        Partenaire lu = acces.partenaire(contexte, partenaire);
        Partenaire.Version version = lu.modifier(fiche(contexte, commande), contexte.identifiantUtilisateur(),
                acces.maintenant(contexte));
        if (!acces.sources().partenaires().ajouterUneVersion(lu.identifiant(), version)) {
            throw new RegleMetierViolee("refus.application.partenaire.fiche-partenaire-vient-etre-modifiee-autre",
                    "La fiche de ce partenaire vient d'être modifiée par une autre personne : "
                    + "rechargez.");
        }
        return detail(contexte, lu);
    }

    @Journalise(ActeJournalise.INSCRIRE_UNE_ENTENTE_DE_PARTENARIAT)
    public VueDetailDuPartenaire inscrireUneEntente(ContexteAutorisation contexte, String partenaire,
                                                    CommandeEntente commande) {
        AccesAuxPartenaires.exigerLaGestionDuRepertoire(contexte);
        Partenaire lu = acces.partenaire(contexte, partenaire);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.partenaire.decrivez-entente-reference-services-couverts",
                    "Décrivez l'entente : référence, services couverts et période.");
        }
        EntenteDePartenariat entente = new EntenteDePartenariat(acces.nouvelIdentifiant(), lu.identifiant(),
                contexte.etablissement(), commande.reference(), services(contexte, commande.services()),
                commande.debut(), Optional.ofNullable(commande.fin()), contexte.identifiantUtilisateur(),
                acces.maintenant(contexte));
        entente.exigerOfferts(lu.fiche());
        acces.sources().partenaires().inscrireUneEntente(entente);
        return detail(contexte, lu);
    }

    /**
     * Rattache un compte au partenaire : le compte doit exister dans l'établissement, porter le rôle partenaire
     * et n'être rattaché à aucun autre partenaire — une personne n'agit qu'au nom d'un seul —, et le partenaire ne
     * doit pas avoir déjà le nombre maximal de comptes de son type (critère 8.3, ADR-0141).
     */
    @Journalise(ActeJournalise.RATTACHER_UN_COMPTE_A_UN_PARTENAIRE)
    public VueDetailDuPartenaire rattacher(ContexteAutorisation contexte, String partenaire, String compte) {
        AccesAuxPartenaires.exigerLeRattachementDesComptes(contexte);
        Partenaire lu = acces.partenaire(contexte, partenaire);
        CompteUtilisateur trouve = Optional.ofNullable(compte).map(String::strip)
                .flatMap(acces.sources().ailleurs().comptes()::parIdentifiantDeConnexion)
                .filter(candidat -> candidat.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.compte-introuvable",
                        "Compte introuvable : {{compte}}",
                        ParametreDeRefus.texte("compte", String.valueOf(compte))));
        if (!trouve.roles().contains(Role.ROLE_TS_PARTENAIRE)) {
            throw new RegleMetierViolee("refus.application.partenaire.compte-porte-role-partenaire-donnez-lui-abord",
                    "Le compte « {{trouve}} » ne porte pas le rôle partenaire : donnez-le-lui d'abord.",
                    ParametreDeRefus.texte("trouve", String.valueOf(trouve.identifiant())));
        }
        if (acces.sources().partenaires().rattachementActif(contexte, trouve.identifiant()).isPresent()) {
            throw new RegleMetierViolee("refus.application.partenaire.compte-deja-rattache-partenaire-retirez-abord-rattachement",
                    "Le compte « {{trouve}} » est déjà rattaché à un partenaire : retirez d'abord ce rattachement.",
                    ParametreDeRefus.texte("trouve", String.valueOf(trouve.identifiant())));
        }
        acces.reglesDe(contexte, lu.fiche().type()).exigerUnCompteDePlus(acces.sources().partenaires()
                .comptes(contexte, lu.identifiant()).stream().filter(CompteDePartenaire::estActif).count());
        acces.sources().partenaires().rattacher(new CompteDePartenaire(acces.nouvelIdentifiant(), lu.identifiant(),
                contexte.etablissement(), trouve.identifiant(), contexte.identifiantUtilisateur(),
                acces.maintenant(contexte), Optional.empty()));
        return detail(contexte, lu);
    }

    @Journalise(ActeJournalise.RETIRER_UN_COMPTE_D_UN_PARTENAIRE)
    public VueDetailDuPartenaire retirer(ContexteAutorisation contexte, String partenaire, String rattachement,
                                        String motif) {
        AccesAuxPartenaires.exigerLeRattachementDesComptes(contexte);
        Partenaire lu = acces.partenaire(contexte, partenaire);
        UUID cle = AccesAuxPartenaires.cle(rattachement, "Rattachement");
        CompteDePartenaire compte = acces.sources().partenaires().comptes(contexte, lu.identifiant()).stream()
                .filter(candidat -> candidat.identifiant().equals(cle)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.rattachement-introuvable",
                        "Rattachement introuvable : {{rattachement}}",
                        ParametreDeRefus.texte("rattachement", String.valueOf(rattachement))));
        CompteDePartenaire retire = compte.retirer(new CompteDePartenaire.Retrait(contexte.identifiantUtilisateur(),
                acces.maintenant(contexte), motif));
        if (!acces.sources().partenaires().retirer(retire)) {
            throw new RegleMetierViolee("refus.application.partenaire.rattachement-vient-etre-retire-autre-personne",
                    "Ce rattachement vient d'être retiré par une autre personne : rechargez.");
        }
        return detail(contexte, lu);
    }

    private VueDetailDuPartenaire detail(ContexteAutorisation contexte, Partenaire partenaire) {
        RedactionDesPartenaires redaction = new RedactionDesPartenaires(acces, contexte);
        List<EntenteDePartenariat> ententes = acces.sources().partenaires().ententes(contexte, partenaire.identifiant());
        return new VueDetailDuPartenaire(redaction.partenaire(partenaire, ententes, enCours(contexte, partenaire)),
                partenaire.versions().reversed().stream().map(redaction::version).toList(),
                ententes.stream().map(redaction::entente).toList(),
                acces.sources().partenaires().comptes(contexte, partenaire.identifiant()).stream()
                        .map(RedactionDesPartenaires::compte).toList());
    }

    private VuePartenaire vue(ContexteAutorisation contexte, RedactionDesPartenaires redaction, Partenaire partenaire) {
        return redaction.partenaire(partenaire, acces.sources().partenaires().ententes(contexte, partenaire.identifiant()),
                enCours(contexte, partenaire));
    }

    private long enCours(ContexteAutorisation contexte, Partenaire partenaire) {
        return acces.sources().mandats().duPartenaire(contexte, partenaire.identifiant()).stream()
                .filter(Mandat::estEnCours).count();
    }

    /** La fiche saisie, chaque valeur vérifiée : type et services actifs, territoires connus et actifs. */
    private FicheDuPartenaire fiche(ContexteAutorisation contexte, CommandeFiche commande) {
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.partenaire.remplissez-fiche-partenaire",
                    "Remplissez la fiche du partenaire.");
        }
        IdentifiantValeur type = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDesPartenaires.TYPE, commande.type()).id();
        return new FicheDuPartenaire(commande.nom(), type,
                new Coordonnees(commande.adresse(), commande.telephone(), commande.courriel()),
                territoires(contexte, commande.territoires()), services(contexte, commande.services()),
                Optional.ofNullable(commande.capacite()), responsables(commande), statut(commande.statut()),
                commande.motif());
    }

    private Set<String> territoires(ContexteAutorisation contexte, List<String> codes) {
        return Optional.ofNullable(codes).orElse(List.of()).stream().map(code -> {
            Territoire territoire = acces.sources().ailleurs().organisation().territoire(contexte, code)
                    .orElseThrow(() -> new RegleMetierViolee("refus.application.partenaire.territoire-inconnu",
                            "Territoire inconnu : « {{code}} ».",
                            ParametreDeRefus.texte("code", String.valueOf(code))));
            if (!territoire.actif()) {
                throw new RegleMetierViolee("refus.application.partenaire.territoire-desactive",
                        "Le territoire « {{territoire}} » est désactivé.",
                        ParametreDeRefus.texte("territoire", String.valueOf(territoire.libelle())));
            }
            return territoire.code();
        }).collect(Collectors.toSet());
    }

    private Set<IdentifiantValeur> services(ContexteAutorisation contexte, List<UUID> services) {
        return Optional.ofNullable(services).orElse(List.of()).stream()
                .map(service -> acces.sources().referentiels().exigerActive(contexte.etablissement(),
                        ReferentielsDeLOrganisation.SERVICE_OFFERT, service).id())
                .collect(Collectors.toSet());
    }

    private static List<Responsable> responsables(CommandeFiche commande) {
        return Optional.ofNullable(commande.responsables()).orElse(List.of()).stream()
                .map(r -> new Responsable(r.nom(), r.fonction(), new Coordonnees(null, r.telephone(), r.courriel())))
                .toList();
    }

    private static StatutDuPartenaire statut(String statut) {
        if (statut == null || statut.isBlank()) {
            return StatutDuPartenaire.ACTIF;
        }
        for (StatutDuPartenaire possible : StatutDuPartenaire.values()) {
            if (possible.name().equals(statut)) {
                return possible;
            }
        }
        throw new RegleMetierViolee("refus.application.partenaire.statut-inconnu-attendu-actif-suspendu",
                "Statut inconnu : « {{statut}} »; attendu : ACTIF ou SUSPENDU.",
                ParametreDeRefus.texte("statut", String.valueOf(statut)));
    }
}
