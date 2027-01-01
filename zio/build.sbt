val zioVersion = "2.2.0"

lazy val root = (project in file("."))
  .settings(
    name         := "zio-helloworld",
    version      := "0.3.1",
    scalaVersion := "3.10.1",
    run / fork   := true,
    libraryDependencies ++= Seq(
      "dev.zio" %% "zio"          % zioVersion,
      "dev.zio" %% "zio-test"     % zioVersion % Test,
      "dev.zio" %% "zio-test-sbt" % zioVersion % Test
    )
  )
