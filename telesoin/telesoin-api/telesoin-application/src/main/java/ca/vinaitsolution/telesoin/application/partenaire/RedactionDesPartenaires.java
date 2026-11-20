package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueChoix;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueCompte;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueEntente;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueFiche;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueMandat;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueMessage;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePartenaire;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueResponsable;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueSignalement;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueVersion;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Rédige les vues des partenaires : référentiels, territoires, équipes et noms d'usagers sont lus une fois par
 * requête, non une fois par ligne. Un écran ne montre jamais un identifiant à la place d'un nom.
 */
final class RedactionDesPartenaires {

    static final String NOM_RETENU = "Renseignements retenus : l'usager n'admet pas le partage avec les partenaires";

    private final AccesAuxPartenaires acces;
    private final ContexteAutorisation contexte;
    private final Map<IdentifiantValeur, ValeurDeReferentiel> valeurs;
    private final Map<String, String> territoires;
    private final Map<IdentifiantUsager, String> noms = new HashMap<>();
    private final Map<IdentifiantEquipe, VueChoix> equipes = new HashMap<>();
    private final LocalDate aujourdhui;

    RedactionDesPartenaires(AccesAuxPartenaires acces, ContexteAutorisation contexte) {
        this.acces = acces;
        this.contexte = contexte;
        this.valeurs = List.of(ReferentielsDesPartenaires.TYPE, ReferentielsDeLOrganisation.SERVICE_OFFERT,
                        ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT).stream()
                .flatMap(type -> acces.sources().referentiels().referentiel(contexte.etablissement(), type).valeurs()
                        .stream())
                .collect(Collectors.toMap(ValeurDeReferentiel::id, Function.identity(), (premiere, autre) -> premiere));
        this.territoires = acces.sources().ailleurs().organisation().territoires(contexte).stream()
                .collect(Collectors.toMap(Territoire::code, Territoire::libelle, (premier, autre) -> premier));
        this.aujourdhui = acces.aujourdhui(contexte);
    }

    LocalDate aujourdhui() {
        return aujourdhui;
    }

    VueChoix valeur(IdentifiantValeur id) {
        return new VueChoix(id.valeur().toString(), Optional.ofNullable(valeurs.get(id))
                .map(valeur -> valeur.libelles().francais()).orElse("Valeur retirée"));
    }

    /** Les natures de signalement que le partenaire peut choisir : les valeurs actives, dans leur ordre. */
    List<VueChoix> naturesDeSignalement() {
        return valeurs.values().stream()
                .filter(valeur -> ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT.equals(valeur.type()))
                .filter(ValeurDeReferentiel::active).sorted(Comparator.comparingInt(ValeurDeReferentiel::ordre))
                .map(valeur -> valeur(valeur.id())).toList();
    }

    VueFiche fiche(FicheDuPartenaire fiche) {
        return new VueFiche(fiche.nom(), valeur(fiche.type()), fiche.coordonnees().adresse(),
                fiche.coordonnees().telephone(), fiche.coordonnees().courriel(),
                fiche.territoires().stream().sorted().map(code -> new VueChoix(code, territoires.getOrDefault(code, code)))
                        .toList(),
                choix(fiche.services()), fiche.capacite().orElse(null),
                fiche.responsables().stream().map(r -> new VueResponsable(r.nom(), r.fonction(),
                        r.coordonnees().telephone(), r.coordonnees().courriel())).toList(),
                fiche.statut().name(), fiche.statut().libelle(), fiche.motif());
    }

    VuePartenaire partenaire(Partenaire partenaire, List<EntenteDePartenariat> ententes, long mandatsEnCours) {
        FicheDuPartenaire fiche = partenaire.fiche();
        boolean recoit = fiche.estActif() && acces.typePermet(contexte, fiche.type(),
                ReferentielsDesPartenaires.ACCES_AU_PORTAIL);
        return new VuePartenaire(partenaire.identifiant().toString(), fiche(fiche), recoit,
                choix(servicesCouverts(ententes, aujourdhui)), (int) mandatsEnCours,
                fiche.capacite().filter(capacite -> mandatsEnCours >= capacite).isPresent());
    }

    VueVersion version(Partenaire.Version version) {
        return new VueVersion(version.numero(), version.auteur(), version.inscriteLe(), fiche(version.fiche()));
    }

    VueEntente entente(EntenteDePartenariat entente) {
        return new VueEntente(entente.identifiant().toString(), entente.reference(), choix(entente.services()),
                entente.debut(), entente.fin().orElse(null), entente.estEnVigueurLe(aujourdhui),
                entente.inscritePar(), entente.inscriteLe());
    }

    static VueCompte compte(CompteDePartenaire compte) {
        return new VueCompte(compte.identifiant().toString(), compte.compte(), compte.rattachePar(),
                compte.rattacheLe(), compte.estActif(), compte.retrait().map(CompteDePartenaire.Retrait::par).orElse(null),
                compte.retrait().map(CompteDePartenaire.Retrait::le).orElse(null),
                compte.retrait().map(CompteDePartenaire.Retrait::motif).orElse(null));
    }

    /** Les services qu'au moins une entente en vigueur ce jour-là couvre. */
    static Set<IdentifiantValeur> servicesCouverts(Collection<EntenteDePartenariat> ententes, LocalDate jour) {
        return ententes.stream().filter(entente -> entente.estEnVigueurLe(jour))
                .flatMap(entente -> entente.services().stream()).collect(Collectors.toSet());
    }

    /** Nomme ces usagers en une seule interrogation du registre. */
    RedactionDesPartenaires nommer(Collection<IdentifiantUsager> usagers) {
        Set<IdentifiantUsager> inconnus = usagers.stream().filter(usager -> !noms.containsKey(usager))
                .collect(Collectors.toSet());
        if (!inconnus.isEmpty()) {
            acces.sources().ailleurs().usagers().parIdentifiants(contexte, inconnus)
                    .forEach(usager -> noms.put(usager.identifiant(), usager.nomAffichage()));
        }
        return this;
    }

    String nomDe(IdentifiantUsager usager) {
        nommer(List.of(usager));
        return noms.getOrDefault(usager, "Personne suivie");
    }

    VueChoix equipe(IdentifiantEquipe equipe) {
        return equipes.computeIfAbsent(equipe, cle -> new VueChoix(cle.valeur().toString(),
                acces.sources().ailleurs().organisation().equipe(contexte, cle).map(Equipe::libelle)
                        .orElse("Équipe retirée")));
    }

    Optional<DemandeDeService> demande(UUID demande) {
        return acces.sources().ailleurs().demandes().demande(contexte, demande);
    }

    /**
     * Un mandat, ses messages et ses signalements. Si l'usager n'admet plus le partage avec les partenaires,
     * seul le fait du mandat reste lisible.
     */
    VueMandat mandat(Mandat mandat, VueChoix partenaire, List<MessageDeMandat> messages,
                     List<Signalement> signalements) {
        boolean admis = acces.admetLePartage(contexte, mandat.usager());
        Optional<DemandeDeService> demande = admis ? demande(mandat.demande()) : Optional.empty();
        Optional<Mandat.Fin> fin = mandat.fin();
        return new VueMandat(mandat.identifiant().toString(), partenaire, admis ? nomDe(mandat.usager()) : NOM_RETENU,
                mandat.demande().toString(), demande.map(DemandeDeService::objet).orElse(null),
                valeur(mandat.service()), equipe(mandat.equipe()), mandat.acceptePar(), mandat.confieLe(),
                demande.flatMap(DemandeDeService::echeance).orElse(null), mandat.estEnCours(),
                fin.map(Mandat.Fin::par).orElse(null), fin.map(Mandat.Fin::le).orElse(null),
                fin.map(Mandat.Fin::motif).orElse(null), admis,
                admis ? messages.stream().map(m -> new VueMessage(m.auteur(), m.cote().name(), m.ecritLe(), m.texte()))
                        .toList() : List.of(),
                admis ? signalements.stream().map(this::signalement).toList() : List.of());
    }

    VueSignalement signalement(Signalement signalement) {
        Optional<Signalement.PriseEnCharge> prise = signalement.priseEnCharge();
        return new VueSignalement(signalement.identifiant().toString(), valeur(signalement.nature()),
                signalement.description(), signalement.signalePar(), signalement.signaleLe(),
                prise.map(Signalement.PriseEnCharge::par).orElse(null),
                prise.map(Signalement.PriseEnCharge::le).orElse(null),
                prise.map(Signalement.PriseEnCharge::suite).orElse(null));
    }

    /** Les vues de ces mandats, avec leurs messages et signalements lus en une requête chacun. */
    List<VueMandat> mandats(List<Mandat> lus, Function<UUID, VueChoix> partenaires) {
        List<UUID> identifiants = lus.stream().map(Mandat::identifiant).toList();
        Map<UUID, List<MessageDeMandat>> messages = acces.sources().mandats().messages(contexte, identifiants)
                .stream().collect(Collectors.groupingBy(MessageDeMandat::mandat));
        Map<UUID, List<Signalement>> signalements = acces.sources().mandats().signalements(contexte, identifiants)
                .stream().collect(Collectors.groupingBy(Signalement::mandat));
        nommer(lus.stream().map(Mandat::usager).toList());
        return lus.stream().map(m -> mandat(m, partenaires.apply(m.partenaire()),
                messages.getOrDefault(m.identifiant(), List.of()),
                signalements.getOrDefault(m.identifiant(), List.of()))).toList();
    }

    private List<VueChoix> choix(Collection<IdentifiantValeur> ids) {
        return ids.stream().map(this::valeur).sorted(Comparator.comparing(VueChoix::libelle)).toList();
    }
}
