--liquibase formatted sql

--changeset telesoin:036-configuration-des-modules
--comment DYN-SA-05 : réglages d'un module pour un établissement, validés par le schéma du module.
--
-- Une ligne par réglage saisi, sous sa forme canonique textuelle. Un réglage omis n'a pas de ligne :
-- la valeur par défaut que déclare la version déployée s'applique, et suit ses évolutions.

create table tenant_module_reglage (
    etablissement varchar(32) not null references etablissement (code),
    module_cle varchar(41) not null,
    reglage varchar(63) not null,
    valeur varchar(500) not null,
    primary key (etablissement, module_cle, reglage)
);
