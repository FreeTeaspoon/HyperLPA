<p align="center">
  <img src="../app/src/main/res/drawable-nodpi/about_logo.png" alt="HyperLPA 아이콘" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <a href="../README.md">English</a> ·
  <a href="zh-Hans.md">简体中文</a> ·
  <a href="zh-Hant.md">繁體中文</a> ·
  <a href="ja.md">日本語</a> ·
  <strong>한국어</strong> ·
  <a href="de.md">Deutsch</a> ·
  <a href="es.md">Español</a> ·
  <a href="fr.md">Français</a> ·
  <a href="pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  호환되는 eUICC 리더기를 통해 eSIM 프로필을 관리하는 네이티브 Android 로컬 프로필 어시스턴트(LPA)입니다.
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Android 검사"></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="GPL-3.0 라이선스"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="GitHub 릴리스"></a>
</p>

Miuix 인터페이스에서 eSIM 프로필을 관리하고 새 요금제를 다운로드하며 간편하게 전환할 수 있습니다.
호환 스마트폰, USB·블루투스 리더기 또는 페어링된 Android 기기를 통해 eUICC에 연결하세요.

---

## 스크린샷

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">프로필</th>
      <th width="33%" align="center">상세 정보</th>
      <th width="33%" align="center">프로필 다운로드</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/ko/profiles.webp"><img src="../screenshots/ko/profiles.webp" alt="프로필"></a></td>
      <td align="center"><a href="../screenshots/ko/profile-details.webp"><img src="../screenshots/ko/profile-details.webp" alt="프로필 상세 정보"></a></td>
      <td align="center"><a href="../screenshots/ko/download.webp"><img src="../screenshots/ko/download.webp" alt="다운로드 확인"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">외관 및 표시</th>
      <th width="33%" align="center">설정</th>
      <th width="33%" align="center">다크 모드</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/ko/appearance.webp"><img src="../screenshots/ko/appearance.webp" alt="외관 편집기"></a></td>
      <td align="center"><a href="../screenshots/ko/settings.webp"><img src="../screenshots/ko/settings.webp" alt="설정"></a></td>
      <td align="center"><a href="../screenshots/ko/profiles-dark.webp"><img src="../screenshots/ko/profiles-dark.webp" alt="다크 모드 프로필"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">알림</th>
      <th width="33%" align="center">도구</th>
      <th width="33%" align="center">초기 설정</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/ko/notifications.webp"><img src="../screenshots/ko/notifications.webp" alt="알림"></a></td>
      <td align="center"><a href="../screenshots/ko/tools.webp"><img src="../screenshots/ko/tools.webp" alt="도구"></a></td>
      <td align="center"><a href="../screenshots/ko/onboarding.webp"><img src="../screenshots/ko/onboarding.webp" alt="초기 설정"></a></td>
    </tr>
  </tbody>
</table>

</div>

스크린샷은 Miuix OS4 Glass와 플로팅 하단 바가 적용된 HyperLPA v0.1.8 화면입니다. 표시된 프로필, 식별자, 메시지는 예시용 가상 데이터이며 통신사 명칭은 제휴를 의미하지 않습니다.

---

## 시작하기

Android 13 이상, 호환되는 eUICC 및 지원되는 리더기가 필요합니다.

1. 대부분의 최신 스마트폰과 태블릿은 [GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases)에서 **`app-arm64-v8a-release.apk`**를 다운로드합니다.
2. **설정 → eUICC 리더기**를 열어 사용할 리더기 백엔드를 활성화하고 리더기를 검색합니다.
3. 리더기를 선택한 뒤 통신사의 활성화 코드 또는 QR 코드로 프로필을 다운로드합니다.

> [!IMPORTANT]
> 스마트폰에 eSIM이 내장되어 있다고 해서 앱이 항상 접근할 수 있는 것은 아닙니다. 하드웨어, 펌웨어, Android 권한, 카드의 APK 서명 허용 목록에 따라 지원 여부가 달라집니다.
> 일반 APK는 공개된 [9eSIM 커뮤니티 키](https://github.com/9esim/9eSIMCommunityKey)로 서명되어 있습니다.

지원하는 리더기 백엔드는 Android OMAPI, NBridge / OTBridge, USB CCID, Bluetooth LE, RemoCard v2입니다. 시스템 권한이 필요한 특권 텔레포니 변형은 소스 빌드로 제공됩니다. 블루투스 리더기는 Android 설정에서 먼저 페어링하고 '근처 기기' 권한을 허용해야 합니다.

구형 ARM 기기 및 x86 에뮬레이터용 APK도 함께 제공됩니다. 기기 ABI에 맞는 파일을 선택하고 릴리스의 `SHA256SUMS`로 무결성을 확인하세요.

HyperLPA의 **설정 → 언어**에서 앱 언어를 직접 선택하거나 시스템 언어를 따를 수 있습니다. 웹 대시보드에서도 **언어** 메뉴를 통해 변경할 수 있습니다.
영어, 스페인어, 중국어(간체), 중국어(번체), 프랑스어, 독일어, 일본어, 한국어, 브라질 포르투갈어를 지원하며, 미번역 항목은 영어로 표시됩니다.

## 기능

- 프로필 활성화, 비활성화, 이름 변경, 삭제 및 태그·알림·통신사 아이콘으로 정리.
- 활성화 코드, QR 코드, `lpa:` 링크를 통한 다운로드, 일괄 대기열, 포그라운드 진행 표시 지원.
- eUICC 저장 공간, 호환성 진단 결과, 프로필 상세 정보 확인 및 대기 중인 알림 처리와 작업 기록 조회.
- 암호화 릴레이를 통한 페어링된 Android 기기의 리더기 원격 관리 및 공유 휴대폰 알림 확인.
- 실시간 축소 미리보기 외관 편집기에서 라이트·다크·시스템 테마, Monet 색상, 효과, 카드 레이아웃 커스터마이징.
- 비밀번호 암호화 설정·메타데이터 백업, 설정 내 검색, 민감 정보가 가려진 지원 보고서 내보내기. 설치된 eSIM 프로필은 카드에 유지됩니다.

## 원격 액세스

[암호화 릴레이](../relay/README.md)로 Android 기기를 페어링하면 원격 기기의 리더기를 관리하고 공유 휴대폰 알림을 볼 수 있습니다. [웹 대시보드](../web/README.md)도 함께 사용할 수 있습니다. 알림 공유에는 Android 알림 접근 권한과 각 뷰어에 대한 개별 승인이 필요합니다.

## 개인정보 보호

HyperLPA는 설정과 프로필 메타데이터를 기기 내부에 저장합니다. 선택 기능인 통신사 아이콘 조회와 프로필 크기 예측은 외부 서비스를 사용하며, 아이콘 요청 시 IP 주소와 통신사 정보가 전달될 수 있습니다. HyperLPA는 설치 보고서를 업로드하지 않습니다.

## 소스에서 빌드

Java 21, Android SDK 37 및 NDK `29.0.14206865`가 필요합니다.

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

디버그 APK는 `app/build/outputs/apk/debug/`에 생성됩니다.

## 크레딧

[OpenEUICC](https://github.com/estkme-group/openeuicc)와 [lpac](https://github.com/estkme-group/lpac)이 LPA 엔진을 제공합니다.
리더기 지원, 통신사 아이콘 조회, 프로필 크기 예측(선택 참조 데이터베이스 포함)은 [NekokoLPA2](https://github.com/iebb/NekokoLPA2)를 참고했습니다. 통신사 아이콘은 [operator-icons](https://operator-icons.pages.dev/)에서 제공됩니다.
인터페이스는 [Miuix](https://github.com/compose-miuix-ui/miuix)를 사용하며 정보 화면과 UI 일부는 [Mishka](https://github.com/YuKongA/Mishka)를 참고했습니다.
초기 설정 컨트롤과 환영 화면 비주얼에는 [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule), [NexioUI](https://github.com/HaoZai000/NexioUI), [SoftGlass](https://github.com/HaoZai000/SoftGlass)가 사용되었습니다.

## 기여

버그 제보나 기능 제안은 [이슈 트래커](https://github.com/FreeTeaspoon/HyperLPA/issues)에 남겨 주세요. 리더기 백엔드, Android 버전, 기기 모델 및 필요 시 민감 정보가 가려진 지원 보고서를 함께 첨부해 주세요. 활성화 코드, eUICC 식별자, 자격 증명은 절대 게시하지 마세요.

새 릴리스를 준비할 때는 [`.github/release-notes/`](../.github/release-notes/)에 태그 이름의 Markdown 파일을 추가하고 새 기능과 수정 사항을 기록하세요. GitHub가 해당 파일을 릴리스 노트로 게시합니다.

HyperLPA는 Kotlin, Jetpack Compose, Miuix, `lpac-jni`로 제작되었습니다.
[GPL-3.0](../LICENSE) 라이선스가 적용되며 서드파티 저작권 표기는 [NOTICE](../NOTICE)에서 확인할 수 있습니다.
