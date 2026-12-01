package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.CriteresDeRecherche;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.domain.usager.VersionDeLaFiche;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Doublures de la fiche usager SAD (ADR-0026), avec les mêmes règles que les adaptateurs JDBC :
 * version vérifiée à l'écriture, historique en ajout seul et numéroté par usager, retrait d'une
 * consigne refusé s'il a déjà eu lieu, lectures bornées à l'établissement du contexte.
 */
public final class FicheUsagerEnMemoire {

    private FicheUsagerEnMemoire() {
    }

    /** Historique : chaque modification ajoutée, dans l'ordre. */
    public static class Historique implements DepotHistoriqueDeLaFiche {

        public final List<ModificationDeLaFiche> modifications = new ArrayList<>();

        @Override
        public void ajouter(ModificationDeLaFiche modification) {
            modifications.add(modification);
        }

        @Override
        public List<VersionDeLaFiche> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            List<ModificationDeLaFiche> siennes = modifications.stream()
                    .filter(modification -> modification.usager().equals(usager))
                    .filter(modification -> modification.etablissement().equals(contexte.etablissement()))
                    .toList();
            return IntStream.range(0, siennes.size()).mapToObj(rang -> new VersionDeLaFiche(rang + 1, siennes.get(rang)))
                    .sorted(Comparator.comparingInt(VersionDeLaFiche::numero).reversed()).toList();
        }
    }

    /** Fiches : la révision écrit la fiche et ajoute sa modification à l'historique, ensemble. */
    public static class Fiches implements DepotFichesUsager {

        public final Map<IdentifiantUsager, FicheUsager> contenu = new HashMap<>();
        private final DepotsEnMemoire.Usagers usagers;
        private final Historique historique;

        public Fiches(DepotsEnMemoire.Usagers usagers, Historique historique) {
            this.usagers = usagers;
            this.historique = historique;
        }

        @Override
        public Optional<FicheUsager> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return Optional.ofNullable(contenu.get(usager))
                    .filter(fiche -> fiche.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<FicheUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> lesUsagers) {
            return lesUsagers.stream().flatMap(usager -> deLUsager(contexte, usager).stream()).toList();
        }

        @Override
        public void enregistrer(FicheUsager.Revision revision) {
            FicheUsager fiche = revision.fiche();
            int enPlace = Optional.ofNullable(contenu.get(fiche.usager())).map(FicheUsager::version).orElse(0);
            if (enPlace != fiche.version() - 1) {
                throw new RegleMetierViolee("La fiche a été modifiée entre-temps.");
            }
            contenu.put(fiche.usager(), fiche);
            historique.ajouter(revision.modification());
        }

        @Override
        public Optional<IdentifiantUsager> porteurDuNumeroDeDossier(ContexteAutorisation contexte, String numero) {
            return premier(contexte, fiche -> fiche.contenu().numeroDeDossier().equals(Optional.of(numero)));
        }

        @Override
        public Optional<IdentifiantUsager> porteurDeLIdentifiant(ContexteAutorisation contexte,
                                                                 IdentifiantSource identifiant) {
            return premier(contexte, fiche -> fiche.contenu().identifiantsSources().contains(identifiant));
        }

        @Override
        public Page<IdentifiantUsager> rechercher(ContexteAutorisation contexte, CriteresDeRecherche criteres,
                                                  Pagination pagination) {
            List<IdentifiantUsager> trouves = usagers.contenu.stream()
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .filter(usager -> repond(usager, contenu.get(usager.identifiant()), criteres))
                    .sorted(Comparator.comparing(Usager::nom).thenComparing(Usager::prenom))
                    .map(Usager::identifiant).toList();
            List<IdentifiantUsager> page = trouves.stream().skip(pagination.decalage()).limit(pagination.taillePage())
                    .toList();
            return new Page<>(page, pagination.numeroPage(), pagination.taillePage(), trouves.size());
        }

        private Optional<IdentifiantUsager> premier(ContexteAutorisation contexte, Predicate<FicheUsager> condition) {
            return contenu.values().stream().filter(fiche -> fiche.etablissement().equals(contexte.etablissement()))
                    .filter(condition).map(FicheUsager::usager).findFirst();
        }

        private static boolean repond(Usager usager, FicheUsager fiche, CriteresDeRecherche criteres) {
            Optional<FicheUsager> laFiche = Optional.ofNullable(fiche);
            return criteres.nom().map(nom -> usager.nom().toLowerCase().startsWith(nom)).orElse(true)
                    && criteres.prenom().map(prenom -> usager.prenom().toLowerCase().startsWith(prenom)).orElse(true)
                    && criteres.dateDeNaissance().map(usager.dateDeNaissance()::equals).orElse(true)
                    && criteres.nam().map(usager.nam().valeur()::equals).orElse(true)
                    && criteres.numeroDeDossier().map(numero -> laFiche
                            .flatMap(trouvee -> trouvee.contenu().numeroDeDossier()).equals(Optional.of(numero)))
                            .orElse(true)
                    && criteres.adresse().map(adresse -> laFiche.stream().flatMap(trouvee -> trouvee.contenu()
                            .adresses().stream()).anyMatch(une -> une.adresseCivique().toLowerCase().startsWith(adresse)
                            || une.municipalite().toLowerCase().startsWith(adresse))).orElse(true)
                    && criteres.identifiantSource().map(valeur -> laFiche.stream().flatMap(trouvee -> trouvee.contenu()
                            .identifiantsSources().stream()).anyMatch(une -> une.valeur().equals(valeur))).orElse(true);
        }
    }

    /** Consignes de sécurité : ajout, retrait unique, lectures. */
    public static class Consignes implements DepotConsignesDeSecurite {

        public final Map<UUID, ConsigneDeSecurite> contenu = new HashMap<>();
        public int interrogationsEnVigueur;

        @Override
        public void ajouter(ConsigneDeSecurite consigne) {
            contenu.put(consigne.identifiant(), consigne);
        }

        @Override
        public void retirer(ConsigneDeSecurite retiree) {
            if (contenu.get(retiree.identifiant()).estRetiree()) {
                throw new RegleMetierViolee("Cette consigne est déjà retirée.");
            }
            contenu.put(retiree.identifiant(), retiree);
        }

        @Override
        public Optional<ConsigneDeSecurite> parIdentifiant(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                           UUID consigne) {
            return Optional.ofNullable(contenu.get(consigne)).filter(trouvee -> trouvee.usager().equals(usager))
                    .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<ConsigneDeSecurite> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.values().stream().filter(consigne -> consigne.usager().equals(usager))
                    .filter(consigne -> consigne.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(ConsigneDeSecurite::consigneeA).reversed()).toList();
        }

        @Override
        public List<ConsigneDeSecurite> enVigueurPour(ContexteAutorisation contexte,
                                                      Collection<IdentifiantUsager> usagers, LocalDate jour) {
            interrogationsEnVigueur++;
            return contenu.values().stream().filter(consigne -> usagers.contains(consigne.usager()))
                    .filter(consigne -> consigne.etablissement().equals(contexte.etablissement()))
                    .filter(consigne -> consigne.estEnVigueurLe(jour)).toList();
        }
    }

    /** Les milieux de vie déclarés (ADR-0172), en ajout seul, bornés à l'établissement du contexte. */
    public static class MilieuxDeVie implements DepotMilieuxDeVie {

        private final List<MilieuDeVie> contenu = new ArrayList<>();

        @Override
        public void declarer(MilieuDeVie milieu) {
            contenu.add(milieu);
        }

        @Override
        public List<MilieuDeVie> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream().filter(milieu -> milieu.usager().equals(usager))
                    .filter(milieu -> milieu.etablissement().equals(contexte.etablissement())).toList();
        }
    }

    /**
     * Les heures autorisées en allocation directe (ADR-0174), en ajout seul, bornées à l'établissement du contexte;
     * une autorisation ne se remplace qu'une fois, comme l'index unique de la base le garantit.
     */
    public static class HeuresAutorisees implements DepotAutorisationsDHeures {

        private final List<AutorisationDHeures> contenu = new ArrayList<>();

        @Override
        public void autoriser(AutorisationDHeures autorisation) {
            if (autorisation.remplace().isPresent() && contenu.stream()
                    .anyMatch(autre -> autre.remplace().equals(autorisation.remplace()))) {
                throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-deja-remplacee",
                        "Cette autorisation est déjà remplacée : remplacez la plus récente.");
            }
            contenu.add(autorisation);
        }

        @Override
        public List<AutorisationDHeures> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream().filter(autorisation -> autorisation.usager().equals(usager))
                    .filter(autorisation -> autorisation.etablissement().equals(contexte.etablissement())).toList();
        }
    }
}
