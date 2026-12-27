# RentHub: Software Requirements Specification

This document describes what RentHub must do, who it is for, and how each requirement is met in the code. The requirements FR-01 to FR-19 come from the project's requirement analysis. FR-20 to FR-34 cover the features added after it.

**Contents**

1. [Introduction](#1-introduction)
2. [Overall description](#2-overall-description)
3. [Functional requirements](#3-functional-requirements)
4. [Non-functional requirements](#4-non-functional-requirements)
5. [Use cases](#5-use-cases)
6. [Business rules](#6-business-rules)
7. [External interfaces](#7-external-interfaces)
8. [Where each requirement is implemented](#8-where-each-requirement-is-implemented)
9. [Out of scope and limits](#9-out-of-scope-and-limits)

Architecture, database and process diagrams are in the [backend README](../README.md). Screenshots are in the [frontend README](https://github.com/Pranay0702/Renthub-frontend#screenshots).

## 1. Introduction

### 1.1 Purpose

Students who move to Kathmandu Valley and other cities to study often have to find a room before they arrive. They rely on brokers, social media posts and visits in person. RentHub lets them search, inspect and book a home online, and gives landlords one place to manage listings, tenants and rent.

### 1.2 Scope

RentHub is a responsive web application with a REST API. It covers the full rental journey: finding a home, taking a 360° tour, visiting it, booking, signing a lease, paying monthly rent and moving out.

### 1.3 Terms

| Term | Meaning |
|---|---|
| Listing | A property a landlord offers for rent |
| Room | A part of a listing that is rented separately |
| Booking | A student's request to rent a listing or room |
| Tenancy | A booking that the landlord has approved |
| 360° tour | A panoramic photo that can be explored in the browser |
| JWT | The signed token that identifies a logged-in user |
| Visit | An appointment to see a home before booking it |
| eSewa, Khalti | Digital wallets used in Nepal |

## 2. Overall description

### 2.1 Users

| User | Description | Main goals |
|---|---|---|
| Student | Mostly aged 18 to 26, often moving from another district | Find a trustworthy, affordable home without travelling |
| Landlord | Property owner or hostel warden | Reach reliable tenants and keep track of bookings and rent |
| Administrator | Runs the platform | Verify identities and remove unsuitable content |

### 2.2 System context

```mermaid
flowchart LR
    S([Student]) -->|"search, visits, booking, rent"| R[RentHub]
    L([Landlord]) -->|"listings, decisions, cash confirmation"| R
    A([Administrator]) -->|"verification, moderation"| R
    R -->|"payment request"| E[eSewa and Khalti]
    E -->|"payment status"| R
    R -->|"password reset, alert and visit emails"| M[Mail server]
    O[OpenStreetMap] -->|"map tiles"| R
```

### 2.3 Operating environment

| Part | Requirement |
|---|---|
| Client | A current version of Chrome, Firefox, Edge or Safari |
| API | Java 21, Spring Boot 3.5 |
| Database | PostgreSQL |
| Web app | React 19, built with Vite 8 |

## 3. Functional requirements

### 3.1 Original requirements

| ID | Module | Requirement | Status |
|---|---|---|---|
| FR-01 | Authentication | Users can register as a student or a landlord | Done |
| FR-02 | Authentication | Users can log in and receive a JWT | Done |
| FR-03 | Authentication | Access is controlled by role | Done |
| FR-04 | Authentication | Users can reset their password with a token sent by email | Done |
| FR-05 | Property | Landlords can create listings with title, type, price, location and amenities | Done |
| FR-06 | Property | A listing can have several photos | Done |
| FR-07 | Property | A listing can have 360° tours | Done |
| FR-08 | Property | Landlords can edit and delete their own listings | Done |
| FR-09 | Search | Students can search by keyword, city, type, price and bedrooms | Done |
| FR-10 | Search | Results update when a filter changes | Done |
| FR-11 | Booking | Students can send a booking request with a move-in date and message | Done |
| FR-12 | Booking | Landlords can approve or reject requests | Done |
| FR-13 | Booking | Students can cancel their pending requests | Done |
| FR-14 | Messaging | Students and landlords can exchange messages that are kept | Done |
| FR-15 | Favourites | Students can save and remove listings | Done |
| FR-16 | Notifications | Booking and message events create notifications | Done |
| FR-17 | Dashboard | The student dashboard shows bookings, notifications and favourites | Done |
| FR-18 | Dashboard | The landlord dashboard shows listings, requests and income | Done |
| FR-19 | Profile | Users can edit their profile and upload profile and banner images | Done |

### 3.2 Added requirements

| ID | Module | Requirement | Status |
|---|---|---|---|
| FR-20 | Payment | Tenants can pay each month's rent by eSewa, Khalti or cash | Done, see [limits](#9-out-of-scope-and-limits) |
| FR-21 | Payment | Tenants are reminded before rent is due | Done |
| FR-22 | Lease | A lease is generated, signed by both sides and downloadable as a PDF | Done |
| FR-23 | Tenancy | Landlords can give notice to vacate, and finished tenancies close automatically | Done |
| FR-24 | Verification | Users can submit an identity document for an administrator to review | Done |
| FR-25 | Search | Students can search the visible map area and see the distance to a college | Done |
| FR-26 | Property | A listing can be divided into rooms that are booked separately | Done |
| FR-27 | Roommates | Students can find roommates by budget and preferred city | Done |
| FR-28 | Recommendations | Students receive suggested listings | Done |
| FR-29 | Reviews and reports | Tenants can review a home, and users can report a listing | Done |
| FR-30 | Administration | Administrators can manage users, listings, verifications and reports | Done |
| FR-31 | Search | Visitors can search without an account and are asked to sign in or sign up when they open a home, then return to it | Done |
| FR-32 | Search | Students can save a search and are told in the app and by email when a new home matches | Done |
| FR-33 | Visits | Students can ask to visit a home, and landlords can accept, decline or suggest another time | Done |
| FR-34 | Visits | Both sides are reminded in the 24 hours before a visit | Done |

## 4. Non-functional requirements

| Category | Requirement | How it is addressed | Evidence |
|---|---|---|---|
| Performance | API responses within 2 seconds under normal load | Paged search, batched queries, indexes, cache, compressed responses | [Load test](../README.md#load-test): no failed requests at 1,000 connections. Typical search took 0.13 s at 100 connections. At 1,000, the slowest 1% took 3.7 s or more |
| Security | Passwords hashed with BCrypt, tokens expire after 24 hours | BCrypt, 24-hour JWT that ends when the password changes, request limits, checked uploads, private storage for identity documents | 88 scripted attack checks passed on a local copy |
| Usability | Responsive on Chrome, Firefox, Edge and Safari | Responsive layout for phones and desktops | Tested in Chrome |
| Reliability | 99% uptime during demonstration and evaluation | Database locking on bookings and payments, scheduled jobs catch up after a restart | Uptime not measured |
| Scalability | Schema and API can grow with new roles and property types | Feature modules, versioned Flyway migrations | By design |
| Maintainability | Modular packages and consistent naming | One package per feature, one interface for payment providers, 85 unit tests | `./mvnw test` |

## 5. Use cases

```mermaid
flowchart LR
    S([Student])
    L([Landlord])
    A([Administrator])
    subgraph RentHub
        U1(Register and log in)
        U2(Search and filter homes)
        U3(View details and 360° tour)
        U18(Save a search and get alerts)
        U19(Arrange a visit)
        U4(Request a booking)
        U5(Pay monthly rent)
        U6(Save favourites)
        U7(Find a roommate)
        U8(Exchange messages)
        U9(Sign the lease)
        U10(Submit identity document)
        U11(Manage listings and media)
        U12(Approve or reject requests)
        U13(Confirm cash rent)
        U14(Give notice to vacate)
        U15(Review verifications)
        U16(Moderate listings and users)
        U17(Resolve reports)
    end
    S --- U1 & U2 & U3 & U18 & U19 & U4 & U5 & U6 & U7 & U8 & U9 & U10
    U1 & U19 & U8 & U9 & U10 & U11 & U12 & U13 & U14 --- L
    U15 & U16 & U17 --- A
```

| Actor | Use case | Priority |
|---|---|---|
| Student | Register and log in | High |
| Student | Search and filter homes | High |
| Student | View details and 360° tour | High |
| Student | Request a booking | High |
| Student | Ask to visit a home | Medium |
| Student | Save a search | Medium |
| Student | Message the landlord | High |
| Student | Save favourites | Medium |
| Student | View notifications | Medium |
| Student | Cancel a request | Medium |
| Landlord | Create, edit and delete listings | High |
| Landlord | Upload photos and 360° tours | High |
| Landlord | Approve or reject requests | High |
| Landlord | Answer visit requests | Medium |
| Landlord | View the dashboard | High |
| Student and landlord | Reset the password | Medium |
| Student and landlord | Update the profile | Low |

### 5.1 Main use case: book a home

| | |
|---|---|
| **Actor** | Student |
| **Before** | The student is logged in and the home is available |
| **Main flow** | 1. The student opens a listing and chooses a room, if it has any.<br>2. The student enters a move-in date, lease length and message.<br>3. RentHub saves the request as pending and notifies the landlord.<br>4. The landlord approves it.<br>5. RentHub marks the home as taken and notifies the student. |
| **Alternatives** | The landlord rejects the request. The student cancels it. |
| **Refused when** | The home is taken, the student already has an open booking for it, or the landlord is unavailable on that date |
| **After** | The student can sign the lease and pay the first month |

## 6. Business rules

| ID | Rule |
|---|---|
| BR-01 | A room cannot have two approved bookings at the same time |
| BR-02 | A student can have only one open booking for each listing |
| BR-03 | Rent is paid in order, one month at a time, and a month cannot be paid twice |
| BR-04 | Only the student can pay for a booking, and only after approval |
| BR-05 | A cash payment counts only after the landlord confirms it |
| BR-06 | An online payment counts only after RentHub confirms it with eSewa or Khalti |
| BR-07 | Notice to vacate is between 7 and 30 days |
| BR-08 | Only a student with an approved booking can review a home, once |
| BR-09 | A password reset link expires after one hour |
| BR-10 | Administrator accounts cannot be created through registration |
| BR-11 | Files can be up to 30 MB each |
| BR-12 | A visit is between 2 hours and 60 days ahead, from 7 am to 7 pm Nepal time |
| BR-13 | A student can have only one open visit for each listing |
| BR-14 | A visit shows phone numbers only after it is accepted |
| BR-15 | A student can keep up to 10 saved searches |

## 7. External interfaces

| Interface | Use |
|---|---|
| REST API | JSON over HTTP, documented at `/swagger-ui.html` |
| eSewa ePay | Signed payment form and status check |
| Khalti ePayment (KPG-2) | Payment page and status check |
| SMTP | Password reset, new home alerts and visit emails |
| OpenStreetMap | Map tiles, shown with Leaflet |

## 8. Where each requirement is implemented

| Requirements | Backend package | Web app page |
|---|---|---|
| FR-01 to FR-04 | `auth` | `/register`, `/login`, `/forgot-password`, `/reset-password` |
| FR-05 to FR-08, FR-26 | `property` | `/landlord/properties/new`, `/landlord/properties/:id/edit` |
| FR-09, FR-10, FR-25 | `property`, `college` | `/search` |
| FR-11 to FR-13, FR-23 | `booking` | `/properties/:id`, `/student/bookings`, `/landlord/bookings` |
| FR-14 | `messaging` | `/messages` |
| FR-15 | `favorite` | `/student/favorites` |
| FR-16 | `notification` | `/notifications` |
| FR-17, FR-18 | `analytics` | `/student/dashboard`, `/landlord/dashboard` |
| FR-19, FR-24 | `auth` | `/profile` |
| FR-20, FR-21 | `payment` | `/student/bookings`, `/student/payments`, `/landlord/payments` |
| FR-22 | `lease` | `/leases/booking/:bookingId` |
| FR-27 | `roommate` | `/student/roommates` |
| FR-28 | `recommendation` | `/student/dashboard` |
| FR-29 | `review`, `report` | `/properties/:id` |
| FR-30 | `admin` | `/admin/dashboard` |
| FR-31 | `auth`, `property` | `/search`, `/login`, `/register`, `/properties/:id` |
| FR-32 | `savedsearch` | `/search`, `/student/saved-searches` |
| FR-33, FR-34 | `visit` | `/properties/:id`, `/student/visits`, `/landlord/visits` |

## 9. Out of scope and limits

- eSewa and Khalti payments have been tested against simulated servers, not the live services. Going live needs merchant details from each.
- Alerts are sent in the app and by email. There are no SMS messages, because they need a paid provider.
- Refunds are handled outside RentHub.
- Lease signatures are recorded with a date and time. They are not certified digital signatures.
- There is no native mobile app. The web app works on phones.
