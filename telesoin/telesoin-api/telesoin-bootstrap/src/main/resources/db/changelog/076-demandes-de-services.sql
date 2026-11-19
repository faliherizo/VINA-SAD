--liquibase formatted sql

--changeset telesoin:076-demandes-de-services
--comment Lot C1 (critères 2.1 à 2.5 du Devis, ADR-0029) : demandes de services, historique en ajout seul, orientations vers une équipe, listes d'attente par service.
--
-- Une demande est rattachée à l'usager du registre (017), au service demandé, à son programme et à sa
-- provenance (valeur_referentiel, 037 et 071), au territoire (071) et à l'équipe qui la porte (009). Ses
-- états sont ceux du cycle de vie configuré par l'établissement (048, objet « demande ») : la demande
-- retient la version de son cycle et le code de son état; sa nature est recopiée pour que la file et
-- ses compteurs se filtrent en base sans relire le cycle.
--
-- Chaque table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de
-- contrat et la destruction ciblée d'un usager l'effacent sans classement particulier (PerimetreDeLExport,
-- PerimetreDeLaDestruction). Comme pour tache (009) et rattachement_usager (071), aucune clé étrangère vers
-- usager ni vers equipe, et aucune clé composite : l'ordre de la destruction ne suit que les clés d'une
-- colonne. Rien d'existant n'est réécrit; aucune demande n'est inventée.

create table demande_service (
    identifiant             uuid          primary key,
    etablissement           varchar(32)   not null references etablissement (code),
    usager_id               uuid          not null,
    service_valeur_id       uuid          not null references valeur_referentiel (id),
    programme_valeur_id     uuid          references valeur_referentiel (id),
    code_territoire         varchar(64),
    provenance_valeur_id    uuid          not null references valeur_referentiel (id),
    priorite_valeur_id      uuid          not null references valeur_referentiel (id),
    objet                   varchar(2000) not null,
    elements_manquants      varchar(1000),
    recue_a                 timestamp     not null,
    echeance                timestamp,
    equipe_id               uuid          not null,
    intervenant             varchar(128),
    etat                    varchar(40)   not null,
    nature                  varchar(16)   not null,
    version_du_cycle        integer       not null,
    premiere_intervention_a timestamp,
    constraint ck_demande_service_echeance check (echeance is null or echeance > recue_a),
    constraint ck_demande_service_premiere_intervention check (premiere_intervention_a is null
                                                                or premiere_intervention_a >= recue_a),
    constraint ck_demande_service_nature check (nature in ('NOUVELLE', 'EN_COURS', 'EN_ATTENTE', 'FERMEE',
                                                           'REFUSEE', 'ANNULEE'))
);
-- La file se lit par établissement, nature et échéance, et la portée d'équipe s'y ajoute.
create index ix_demande_service_file on demande_service (etablissement, nature, echeance);
create index ix_demande_service_equipe on demande_service (etablissement, equipe_id);
create index ix_demande_service_usager on demande_service (etablissement, usager_id);
-- Le rapport des délais part de la date de réception.
create index ix_demande_service_reception on demande_service (etablissement, recue_a);

-- Historique (critères 2.2 et 2.3) : une ligne par geste, en ajout seul. Deux instants, parce qu'ils
-- diffèrent : quand le fait est survenu (une demande reçue la veille, une visite faite avant d'être
-- consignée), et quand il a été inscrit. Le rang ordonne les lignes d'une demande et refuse deux gestes
-- concurrents qui prétendraient au même rang.
create table demande_evenement (
    identifiant      uuid          primary key,
    demande_id       uuid          not null references demande_service (identifiant),
    rang             integer       not null,
    etablissement    varchar(32)   not null,
    usager_id        uuid          not null,
    nature           varchar(24)   not null,
    etat             varchar(40)   not null,
    nature_etat      varchar(16)   not null,
    transition       varchar(40),
    version_du_cycle integer       not null,
    avant            varchar(1000),
    apres            varchar(1000),
    motif            varchar(512),
    auteur           varchar(128)  not null,
    survenue_a       timestamp     not null,
    consigne_a       timestamp     not null,
    constraint uq_demande_evenement_rang unique (demande_id, rang),
    constraint ck_demande_evenement_transition check ((nature = 'TRANSITION' and transition is not null)
                                                     or (nature <> 'TRANSITION' and transition is null))
);
create index ix_demande_evenement_etablissement on demande_evenement (etablissement, nature);

-- Orientation vers un destinataire (critère 2.4). Le destinataire est une équipe de l'établissement; le
-- partenaire autorisé viendra par une autre valeur de destinataire_type et sa propre colonne, sans
-- toucher aux orientations existantes. Une seule réponse, inscrite d'un coup.
create table demande_orientation (
    identifiant         uuid          primary key,
    demande_id          uuid          not null references demande_service (identifiant),
    etablissement       varchar(32)   not null references etablissement (code),
    usager_id           uuid          not null,
    equipe_emettrice    uuid          not null,
    destinataire_type   varchar(16)   not null,
    destinataire_equipe uuid,
    motif               varchar(1000) not null,
    proposee_par        varchar(128)  not null,
    proposee_a          timestamp     not null,
    statut              varchar(16)   not null,
    repondue_par        varchar(128),
    repondue_a          timestamp,
    motif_reponse       varchar(512),
    constraint ck_demande_orientation_destinataire check (destinataire_type = 'EQUIPE'
                                                          and destinataire_equipe is not null),
    constraint ck_demande_orientation_reponse check (
        (statut = 'PROPOSEE' and repondue_par is null and repondue_a is null and motif_reponse is null)
        or (statut = 'ACCEPTEE' and repondue_par is not null and repondue_a is not null)
        or (statut in ('REFUSEE', 'RETIREE') and repondue_par is not null and repondue_a is not null
            and motif_reponse is not null))
);
create index ix_demande_orientation_demande on demande_orientation (etablissement, demande_id);
create index ix_demande_orientation_attente on demande_orientation (etablissement, statut, destinataire_equipe);

create table demande_orientation_commentaire (
    identifiant    uuid          primary key,
    orientation_id uuid          not null references demande_orientation (identifiant),
    etablissement  varchar(32)   not null,
    usager_id      uuid          not null,
    auteur         varchar(128)  not null,
    ecrit_a        timestamp     not null,
    texte          varchar(1000) not null
);
create index ix_demande_orientation_commentaire on demande_orientation_commentaire (orientation_id, ecrit_a);

-- Listes d'attente par service (critère 2.5) : une inscription par passage d'une demande sur la liste de
-- son service; la priorité courante y est, son historique à côté, en ajout seul.
create table liste_attente_inscription (
    identifiant        uuid         primary key,
    demande_id         uuid         not null references demande_service (identifiant),
    etablissement      varchar(32)  not null references etablissement (code),
    usager_id          uuid         not null,
    service_valeur_id  uuid         not null references valeur_referentiel (id),
    equipe_id          uuid         not null,
    priorite_valeur_id uuid         not null references valeur_referentiel (id),
    inscrite_a         timestamp    not null,
    inscrite_par       varchar(128) not null,
    sortie_a           timestamp,
    sortie_par         varchar(128),
    motif_sortie       varchar(512),
    constraint ck_liste_attente_sortie check (
        (sortie_a is null and sortie_par is null and motif_sortie is null)
        or (sortie_a is not null and sortie_par is not null and motif_sortie is not null))
);
create index ix_liste_attente_service on liste_attente_inscription (etablissement, service_valeur_id, sortie_a);
create index ix_liste_attente_demande on liste_attente_inscription (etablissement, demande_id);

create table liste_attente_priorite (
    identifiant    uuid         primary key,
    inscription_id uuid         not null references liste_attente_inscription (identifiant),
    rang           integer      not null,
    etablissement  varchar(32)  not null,
    usager_id      uuid         not null,
    avant_valeur_id uuid        references valeur_referentiel (id),
    apres_valeur_id uuid        not null references valeur_referentiel (id),
    auteur         varchar(128) not null,
    survenu_a      timestamp    not null,
    motif          varchar(512),
    constraint uq_liste_attente_priorite_rang unique (inscription_id, rang),
    constraint ck_liste_attente_priorite_motif check (avant_valeur_id is null or motif is not null)
);

comment on table demande_service is 'Demande de services adressée au soutien à domicile (critères 2.1 à 2.5 du Devis, ADR-0029).';
comment on column demande_service.identifiant is 'Identifiant de la demande.';
comment on column demande_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column demande_service.usager_id is 'Usager visé (usager.identifiant).';
comment on column demande_service.service_valeur_id is 'Service demandé (valeur_referentiel.id, type service-offert).';
comment on column demande_service.programme_valeur_id is 'Programme clientèle (valeur_referentiel.id, type programme); NULL si non précisé.';
comment on column demande_service.code_territoire is 'Territoire de la demande (territoire.code); NULL si l''usager n''est pas rattaché.';
comment on column demande_service.provenance_valeur_id is 'Provenance de la demande (valeur_referentiel.id, type provenance-de-demande).';
comment on column demande_service.priorite_valeur_id is 'Priorité courante (valeur_referentiel.id, type priorite-de-demande).';
comment on column demande_service.objet is 'Ce qui est demandé, et pour qui.';
comment on column demande_service.elements_manquants is 'Ce qui manque pour traiter la demande; NULL si elle est complète.';
comment on column demande_service.recue_a is 'Instant de réception de la demande (UTC), premier jalon du critère 2.3.';
comment on column demande_service.echeance is 'Échéance de traitement (UTC); NULL si aucune.';
comment on column demande_service.equipe_id is 'Équipe qui porte la demande (equipe.identifiant); borne la portée de lecture.';
comment on column demande_service.intervenant is 'Intervenant assigné (compte); NULL si la demande n''est portée que par son équipe.';
comment on column demande_service.etat is 'Code de l''état courant dans la version du cycle de vie retenue (cycle_de_vie_etat.code).';
comment on column demande_service.nature is 'Nature de l''état courant (NOUVELLE, EN_COURS, EN_ATTENTE, FERMEE, REFUSEE, ANNULEE).';
comment on column demande_service.version_du_cycle is 'Version du cycle de vie retenue à la réception (cycle_de_vie_version.version).';
comment on column demande_service.premiere_intervention_a is 'Instant de la première intervention déclarée (UTC); NULL si aucune.';

comment on table demande_evenement is 'Historique d''une demande de services (critères 2.2 et 2.3); en ajout seul, chaque ligne immuable.';
comment on column demande_evenement.identifiant is 'Identifiant de la ligne.';
comment on column demande_evenement.demande_id is 'Demande (demande_service.identifiant).';
comment on column demande_evenement.rang is 'Rang de la ligne dans l''historique de la demande, à partir de 1.';
comment on column demande_evenement.etablissement is 'Établissement de la demande (etablissement.code).';
comment on column demande_evenement.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column demande_evenement.nature is 'Ce que la ligne consigne : RECEPTION, TRANSITION, ASSIGNATION, PRIORISATION, ECHEANCE, COMPLETUDE, PREMIERE_INTERVENTION ou ORIENTATION.';
comment on column demande_evenement.etat is 'Code de l''état de la demande après la ligne.';
comment on column demande_evenement.nature_etat is 'Nature de cet état; la prise en charge est la première arrivée en EN_COURS.';
comment on column demande_evenement.transition is 'Code de la transition empruntée; NULL hors des transitions du cycle.';
comment on column demande_evenement.version_du_cycle is 'Version du cycle de vie suivie par la demande.';
comment on column demande_evenement.avant is 'Valeur avant le changement (intervenant, priorité, échéance, équipe, éléments manquants); NULL si aucune.';
comment on column demande_evenement.apres is 'Valeur après le changement; NULL si aucune.';
comment on column demande_evenement.motif is 'Motif saisi; NULL si le geste n''en exige pas.';
comment on column demande_evenement.auteur is 'Compte qui a fait le geste.';
comment on column demande_evenement.survenue_a is 'Instant où le fait est survenu (UTC); sert au calcul des délais.';
comment on column demande_evenement.consigne_a is 'Instant où la ligne a été inscrite (UTC).';

comment on table demande_orientation is 'Orientation d''une demande vers un destinataire et sa réponse unique (critère 2.4).';
comment on column demande_orientation.identifiant is 'Identifiant de l''orientation.';
comment on column demande_orientation.demande_id is 'Demande orientée (demande_service.identifiant).';
comment on column demande_orientation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column demande_orientation.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column demande_orientation.equipe_emettrice is 'Équipe qui portait la demande à l''orientation (equipe.identifiant).';
comment on column demande_orientation.destinataire_type is 'Nature du destinataire : EQUIPE; le partenaire autorisé s''ajoutera ici.';
comment on column demande_orientation.destinataire_equipe is 'Équipe destinataire (equipe.identifiant).';
comment on column demande_orientation.motif is 'Pourquoi la demande est orientée.';
comment on column demande_orientation.proposee_par is 'Compte qui a orienté la demande.';
comment on column demande_orientation.proposee_a is 'Instant de l''orientation (UTC).';
comment on column demande_orientation.statut is 'PROPOSEE, puis une seule réponse : ACCEPTEE, REFUSEE ou RETIREE.';
comment on column demande_orientation.repondue_par is 'Compte qui a répondu; NULL tant qu''aucune réponse n''est venue.';
comment on column demande_orientation.repondue_a is 'Instant de la réponse (UTC).';
comment on column demande_orientation.motif_reponse is 'Motif d''un refus ou d''un retrait, obligatoire pour eux.';

comment on table demande_orientation_commentaire is 'Commentaires échangés sur une orientation (critère 2.4); en ajout seul.';
comment on column demande_orientation_commentaire.identifiant is 'Identifiant du commentaire.';
comment on column demande_orientation_commentaire.orientation_id is 'Orientation commentée (demande_orientation.identifiant).';
comment on column demande_orientation_commentaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column demande_orientation_commentaire.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column demande_orientation_commentaire.auteur is 'Compte auteur du commentaire.';
comment on column demande_orientation_commentaire.ecrit_a is 'Instant du commentaire (UTC).';
comment on column demande_orientation_commentaire.texte is 'Texte du commentaire.';

comment on table liste_attente_inscription is 'Inscription d''une demande sur la liste d''attente de son service (critère 2.5).';
comment on column liste_attente_inscription.identifiant is 'Identifiant de l''inscription.';
comment on column liste_attente_inscription.demande_id is 'Demande inscrite (demande_service.identifiant).';
comment on column liste_attente_inscription.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liste_attente_inscription.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column liste_attente_inscription.service_valeur_id is 'Service dont c''est la liste (valeur_referentiel.id, type service-offert).';
comment on column liste_attente_inscription.equipe_id is 'Équipe qui portait la demande à l''inscription (equipe.identifiant); borne la portée.';
comment on column liste_attente_inscription.priorite_valeur_id is 'Priorité courante (valeur_referentiel.id, type priorite-de-demande).';
comment on column liste_attente_inscription.inscrite_a is 'Date et heure d''inscription (UTC); point de départ du délai d''attente.';
comment on column liste_attente_inscription.inscrite_par is 'Compte qui a inscrit la demande.';
comment on column liste_attente_inscription.sortie_a is 'Instant de sortie de la liste (UTC); NULL tant qu''elle y est.';
comment on column liste_attente_inscription.sortie_par is 'Compte qui a sorti l''inscription de la liste.';
comment on column liste_attente_inscription.motif_sortie is 'Motif de la sortie (prise en charge, refus, déménagement…).';

comment on table liste_attente_priorite is 'Historique des priorités d''une inscription en liste d''attente (critère 2.5); en ajout seul.';
comment on column liste_attente_priorite.identifiant is 'Identifiant de la ligne.';
comment on column liste_attente_priorite.inscription_id is 'Inscription (liste_attente_inscription.identifiant).';
comment on column liste_attente_priorite.rang is 'Rang de la ligne dans l''historique de l''inscription, à partir de 1.';
comment on column liste_attente_priorite.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liste_attente_priorite.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column liste_attente_priorite.avant_valeur_id is 'Priorité antérieure (valeur_referentiel.id); NULL pour la ligne de l''inscription.';
comment on column liste_attente_priorite.apres_valeur_id is 'Priorité retenue (valeur_referentiel.id).';
comment on column liste_attente_priorite.auteur is 'Compte qui a inscrit ou changé la priorité.';
comment on column liste_attente_priorite.survenu_a is 'Instant du changement (UTC).';
comment on column liste_attente_priorite.motif is 'Motif du changement, obligatoire hors de l''inscription.';

--changeset telesoin:076-demandes-de-services-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 2.2, 2.4 et 2.5 : historiques des demandes, commentaires d'orientation et historique des priorités en ajout seul; orientation répondue une fois; imposé par la base, seules les destructions sur instruction (FONC-S06, FONC-S07) effacent.
--
-- Mêmes deux exceptions que l'historique clinique (062), celui des tâches (067) et celui de la fiche
-- (073), aux mêmes conditions vérifiées par la base. Une orientation admet une seule mise à jour :
-- l'inscription de sa réponse, quand elle n'en a pas, sans toucher à rien de ce qui a été proposé.
create function historique_des_demandes_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    end if;
    raise exception 'L''historique des demandes est en ajout seul, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger demande_evenement_ajout_seul before update or delete on demande_evenement
    for each row execute function historique_des_demandes_en_ajout_seul();
create trigger demande_evenement_sans_troncature before truncate on demande_evenement
    for each statement execute function historique_des_demandes_en_ajout_seul();
create trigger demande_orientation_commentaire_ajout_seul before update or delete on demande_orientation_commentaire
    for each row execute function historique_des_demandes_en_ajout_seul();
create trigger demande_orientation_commentaire_sans_troncature before truncate on demande_orientation_commentaire
    for each statement execute function historique_des_demandes_en_ajout_seul();
create trigger liste_attente_priorite_ajout_seul before update or delete on liste_attente_priorite
    for each row execute function historique_des_demandes_en_ajout_seul();
create trigger liste_attente_priorite_sans_troncature before truncate on liste_attente_priorite
    for each statement execute function historique_des_demandes_en_ajout_seul();

create function orientation_repondue_une_fois() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        if old.statut = 'PROPOSEE' and new.statut <> 'PROPOSEE'
           and (new.identifiant, new.demande_id, new.etablissement, new.usager_id, new.equipe_emettrice,
                new.destinataire_type, new.destinataire_equipe, new.motif, new.proposee_par, new.proposee_a)
               is not distinct from
               (old.identifiant, old.demande_id, old.etablissement, old.usager_id, old.equipe_emettrice,
                old.destinataire_type, old.destinataire_equipe, old.motif, old.proposee_par, old.proposee_a) then
            return new;
        end if;
    end if;
    raise exception 'Une orientation reçoit une seule réponse, sans être réécrite ni supprimée : % refusé.', tg_op;
end;
$$;

create trigger demande_orientation_reponse_unique before update or delete on demande_orientation
    for each row execute function orientation_repondue_une_fois();
create trigger demande_orientation_sans_troncature before truncate on demande_orientation
    for each statement execute function orientation_repondue_une_fois();

comment on function historique_des_demandes_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature de l''historique des demandes, des commentaires d''orientation et de l''historique des priorités en liste d''attente (critères 2.2 à 2.5), sauf la suppression par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
comment on function orientation_repondue_une_fois() is 'N''admet sur une orientation de demande que l''inscription unique de sa réponse (critère 2.4); la suppression seulement par une destruction sur instruction en cours.';
