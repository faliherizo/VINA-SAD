package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Dépôts en mémoire du répertoire des partenaires et des mandats (ADR-0047), fidèles au contrat des adaptateurs
 * JDBC : établissement filtré à la lecture, versions et messages en ajout seul, clôtures inscrites une fois. Une
 * écriture concurrente se simule par un drapeau.
 */
public final class PartenairesEnMemoire {

    private PartenairesEnMemoire() {
    }

    public static final class Partenaires implements DepotPartenaires {

        private final Map<UUID, Partenaire> contenu = new LinkedHashMap<>();
        private final List<EntenteDePartenariat> ententes = new ArrayList<>();
        private final Map<UUID, CompteDePartenaire> comptes = new LinkedHashMap<>();
        /** La prochaine écriture conditionnelle (version, retrait) est refusée, comme une écriture concurrente. */
        public boolean concurrence;

        @Override
        public void inscrire(Partenaire partenaire) {
            contenu.put(partenaire.identifiant(), copie(partenaire));
        }

        @Override
        public boolean ajouterUneVersion(UUID partenaire, Partenaire.Version version) {
            Partenaire lu = contenu.get(partenaire);
            if (concurrence || lu.versions().size() >= version.numero()) {
                return false;
            }
            List<Partenaire.Version> versions = new ArrayList<>(lu.versions());
            versions.add(version);
            contenu.put(partenaire, new Partenaire(partenaire, lu.etablissement(), versions));
            return true;
        }

        @Override
        public Optional<Partenaire> partenaire(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(contenu.get(identifiant))
                    .filter(p -> p.etablissement().equals(contexte.etablissement())).map(Partenaires::copie);
        }

        @Override
        public List<Partenaire> partenaires(ContexteAutorisation contexte) {
            return contenu.values().stream().filter(p -> p.etablissement().equals(contexte.etablissement()))
                    .map(Partenaires::copie).toList();
        }

        @Override
        public void inscrireUneEntente(EntenteDePartenariat entente) {
            ententes.add(entente);
        }

        @Override
        public List<EntenteDePartenariat> ententes(ContexteAutorisation contexte, UUID partenaire) {
            return ententes.stream().filter(e -> e.etablissement().equals(contexte.etablissement()))
                    .filter(e -> e.partenaire().equals(partenaire))
                    .sorted(Comparator.comparing(EntenteDePartenariat::debut).reversed()).toList();
        }

        @Override
        public void rattacher(CompteDePartenaire compte) {
            comptes.put(compte.identifiant(), compte);
        }

        @Override
        public boolean retirer(CompteDePartenaire retire) {
            if (concurrence || !comptes.get(retire.identifiant()).estActif()) {
                return false;
            }
            comptes.put(retire.identifiant(), retire);
            return true;
        }

        @Override
        public List<CompteDePartenaire> comptes(ContexteAutorisation contexte, UUID partenaire) {
            return comptes.values().stream().filter(c -> c.etablissement().equals(contexte.etablissement()))
                    .filter(c -> c.partenaire().equals(partenaire)).toList().reversed();
        }

        @Override
        public Optional<CompteDePartenaire> rattachementActif(ContexteAutorisation contexte, String compte) {
            return comptes.values().stream().filter(c -> c.etablissement().equals(contexte.etablissement()))
                    .filter(c -> c.compte().equals(compte)).filter(CompteDePartenaire::estActif).findFirst();
        }

        /** Copié à l'écriture et à la lecture : une version ajoutée en mémoire ne s'inscrit que par le dépôt. */
        private static Partenaire copie(Partenaire partenaire) {
            return new Partenaire(partenaire.identifiant(), partenaire.etablissement(), partenaire.versions());
        }
    }

    public static final class Mandats implements DepotMandats {

        private final Map<UUID, Mandat> contenu = new LinkedHashMap<>();
        private final List<MessageDeMandat> messages = new ArrayList<>();
        private final Map<UUID, Signalement> signalements = new LinkedHashMap<>();
        /** La prochaine clôture (fin, prise en charge) est refusée, comme une écriture concurrente. */
        public boolean concurrence;

        @Override
        public void confier(Mandat mandat) {
            contenu.put(mandat.identifiant(), mandat);
        }

        @Override
        public boolean terminer(Mandat termine) {
            if (concurrence || !contenu.get(termine.identifiant()).estEnCours()) {
                return false;
            }
            contenu.put(termine.identifiant(), termine);
            return true;
        }

        @Override
        public Optional<Mandat> mandat(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(contenu.get(identifiant))
                    .filter(m -> m.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<Mandat> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
            return recents(contexte).filter(m -> m.partenaire().equals(partenaire)).toList();
        }

        @Override
        public List<Mandat> desEquipes(ContexteAutorisation contexte, PorteeDeLecture portee) {
            return recents(contexte).filter(m -> portee.couvre(Optional.of(m.equipe()))).toList();
        }

        private java.util.stream.Stream<Mandat> recents(ContexteAutorisation contexte) {
            return contenu.values().stream().filter(m -> m.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(Mandat::confieLe).reversed());
        }

        @Override
        public void ecrire(MessageDeMandat message) {
            messages.add(message);
        }

        @Override
        public List<MessageDeMandat> messages(ContexteAutorisation contexte, Collection<UUID> mandats) {
            return messages.stream().filter(m -> mandats.contains(m.mandat())).toList();
        }

        @Override
        public void signaler(Signalement signalement) {
            signalements.put(signalement.identifiant(), signalement);
        }

        @Override
        public boolean prendreEnCharge(Signalement pris) {
            if (concurrence || signalements.get(pris.identifiant()).estPrisEnCharge()) {
                return false;
            }
            signalements.put(pris.identifiant(), pris);
            return true;
        }

        @Override
        public Optional<Signalement> signalement(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(signalements.get(identifiant))
                    .filter(s -> mandat(contexte, s.mandat()).isPresent());
        }

        @Override
        public List<Signalement> signalements(ContexteAutorisation contexte, Collection<UUID> mandats) {
            return signalements.values().stream().filter(s -> mandats.contains(s.mandat()))
                    .sorted(Comparator.comparing(Signalement::signaleLe).reversed()).toList();
        }
    }
}
