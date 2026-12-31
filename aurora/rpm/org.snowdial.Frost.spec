%global __provides_exclude_from ^%{_datadir}/org.snowdial.Frost/lib/.*$
%global __requires_exclude ^libfrost[.]so.*$
Name: org.snowdial.Frost
Summary: Winter music player
Version: 1.1.1
Release: 1
License: MIT
Source0: %{name}-%{version}.tar.bz2
BuildRequires: pkgconfig(auroraapp)
BuildRequires: pkgconfig(Qt5Quick)
BuildRequires: pkgconfig(Qt5Concurrent)
BuildRequires: pkgconfig(Qt5Multimedia)
%description
Offline music player with three winter skins and a Kotlin Multiplatform core.

%prep
%autosetup

%build
%qmake5 FROST_ARCH=%{_arch}
%make_build

%install
%make_install

%files
%{_bindir}/%{name}
%defattr(644,root,root,755)
%{_datadir}/%{name}
%{_datadir}/applications/%{name}.desktop
%{_datadir}/icons/hicolor/*/apps/%{name}.png
